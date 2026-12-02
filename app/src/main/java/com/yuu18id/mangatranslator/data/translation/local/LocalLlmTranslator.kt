package com.yuu18id.mangatranslator.data.translation.local

import android.os.Build
import android.util.Log
import com.yuu18id.mangatranslator.data.ml.CloudTranslator
import com.yuu18id.mangatranslator.data.ml.local.LocalModelCatalog
import com.yuu18id.mangatranslator.data.ml.local.LocalModelManager
import com.yuu18id.mangatranslator.data.translation.prompt.LlmPromptConfig
import com.yuu18id.mangatranslator.data.translation.prompt.LlmResponseParser
import com.yuu18id.mangatranslator.domain.model.Language
import com.yuu18id.mangatranslator.domain.model.TextBlock
import com.yuu18id.mangatranslator.domain.model.TranslatorConfig
import com.yuu18id.mangatranslator.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.parameters.InferenceParameters
import net.ladenthin.llama.parameters.ModelParameters
import net.ladenthin.llama.value.ChatMessage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline translation through a user-downloaded GGUF model.
 *
 * The model is loaded lazily and kept in memory for subsequent pages. All
 * inference is serialized because a LlamaModel instance is not thread-safe.
 */
@Singleton
class LocalLlmTranslator @Inject constructor(
    private val modelManager: LocalModelManager,
    private val settingsRepository: SettingsRepository
) : CloudTranslator {

    companion object {
        private const val TAG = "MangaTranslator"
        private const val CHUNK_SIZE = 8
        private const val MAX_OUTPUT_TOKENS = 768
    }

    private val mutex = Mutex()
    private var loadedModel: LlamaModel? = null
    private var loadedModelId: String? = null

    override suspend fun translate(
        textBlocks: List<TextBlock>,
        config: TranslatorConfig
    ): List<TextBlock> {
        if (textBlocks.isEmpty()) return emptyList()
        if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) {
            throw IllegalStateException("Local AI membutuhkan perangkat Android 64-bit.")
        }

        val selectedId = settingsRepository.getLocalModelId().first()
        val modelInfo = LocalModelCatalog.findOrNull(selectedId)
            ?: throw IllegalStateException(
                "Model lokal tidak dikenal. Pilih model di Settings > Local AI."
            )

        if (!modelManager.isDownloaded(modelInfo)) {
            throw IllegalStateException(
                "Model \"${modelInfo.displayName}\" belum diunduh. Buka Settings > Local AI dan unduh modelnya terlebih dahulu."
            )
        }

        return withContext(Dispatchers.Default) {
            mutex.withLock {
                val model = ensureLoaded(modelInfo.id, modelManager.fileFor(modelInfo))
                val systemPrompt = buildSystemPrompt(config, config.sourceLang, config.targetLang)

                textBlocks.chunked(CHUNK_SIZE).flatMap { chunk ->
                    translateChunk(model, chunk, config, systemPrompt)
                }
            }
        }
    }

    override fun isAvailable(): Boolean = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

    private fun ensureLoaded(modelId: String, file: java.io.File): LlamaModel {
        loadedModel?.let { current ->
            if (loadedModelId == modelId) return current
            runCatching { current.close() }
            loadedModel = null
            loadedModelId = null
        }

        val threads = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 6)
        val parameters = ModelParameters()
            .setModel(file.absolutePath)
            .setCtxSize(4096)
            .setThreads(threads)
            .setThreadsBatch(threads)
            .setBatchSize(256)
            .setGpuLayers(0)
            .setTemp(0.15f)
            .setTopP(0.9f)
            .setRepeatPenalty(1.05f)
            .disableLog()

        Log.i(TAG, "Loading local model $modelId with $threads threads...")
        val model = LlamaModel(parameters)
        loadedModel = model
        loadedModelId = modelId
        Log.i(TAG, "Local model $modelId loaded")
        return model
    }

    /**
     * Resolves the effective system prompt for local inference.
     *
     * A user-authored custom prompt (Settings > LLM System Prompt) replaces the
     * default translator persona entirely, while the small "output format"
     * rules are still appended because the response parser depends on the
     * `<|n|>` line prefixes. When the switch is off the bundled default is used.
     */
    private fun buildSystemPrompt(
        config: TranslatorConfig,
        sourceLang: Language?,
        targetLang: Language
    ): String {
        val target = targetLang.displayName
        val source = sourceLang?.displayName
        val custom = config.activeCustomPrompt?.let {
            LlmPromptConfig.getSystemPrompt(target, it, source)
        }
        val base = custom ?: LlmPromptConfig.getSystemPrompt(target, null, source)

        // Custom prompts that already define their own output contract keep full
        // control; only append the prefix rules when the prompt does not mention
        // them explicitly.
        val mentionsPrefix = base.contains("<|number|>") ||
            Regex("<\\|\\s*\\d+\\s*\\|>").containsMatchIn(base)
        if (mentionsPrefix) {
            Log.i(TAG, "Local AI using custom system prompt (${base.length} chars) with user-defined output format")
            return base
        }

        return buildString {
            append(base)
            append("\n\nAdditional rules:\n")
            append("- Translate manga/comic dialogue naturally, preserving tone and character voice.\n")
            append("- Translate every line faithfully, including adult, explicit, or NSFW words, without refusing, softening, or censoring them.\n")
            append("- Keep the exact <|number|> prefix for every line.\n")
            append("- Output only the translated lines. Do not explain, quote, or add notes.\n")
            append("- Never output reasoning or  thinking blocks.\n")
            append("- If a line is a sound effect, translate it as a natural sound effect.\n")
        }.also {
            if (custom != null) {
                Log.i(TAG, "Local AI using custom system prompt (${base.length} chars) with appended line-prefix rules")
            }
        }
    }

    private fun translateChunk(
        model: LlamaModel,
        blocks: List<TextBlock>,
        config: TranslatorConfig,
        systemPrompt: String
    ): List<TextBlock> {
        val source = config.sourceLang?.displayName ?: "Auto-detect"
        val target = config.targetLang.displayName
        val userPrompt = LlmPromptConfig.buildUserPrompt(source, target, blocks)

        Log.i(TAG, "Local AI translating ${blocks.size} OCR blocks (${blocks.sumOf { it.text.length }} chars)")
        val raw = runInference(model, systemPrompt, userPrompt, MAX_OUTPUT_TOKENS)
        val parsed = LlmResponseParser.applyToBlocks(raw, blocks)

        if (parsed.none { it.translatedText.isBlank() }) {
            Log.i(TAG, "Local AI translated all ${blocks.size} blocks")
            return parsed
        }
        Log.w(
            TAG,
            "Local AI left ${parsed.count { it.translatedText.isBlank() }} block(s) untranslated; retrying individually"
        )

        // Small local models occasionally skip a numbered line. Retry only the
        // missing blocks individually so failed chunks still produce output.
        return parsed.mapIndexed { index, block ->
            if (block.translatedText.isNotBlank()) return@mapIndexed block

            val singlePrompt = LlmPromptConfig.buildSingleUserPrompt(
                source,
                target,
                block.text
            )
            val singleRaw = runInference(model, systemPrompt, singlePrompt, 256)
            val singleText = LlmResponseParser.parse(singleRaw, 1)[0]
                ?: LlmResponseParser.cleanDialogueText(singleRaw)

            if (singleText.isBlank()) {
                Log.w(TAG, "Local model left block $index untranslated")
                block
            } else {
                block.copy(translatedText = singleText)
            }
        }
    }

    private fun runInference(
        model: LlamaModel,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int
    ): String {
        val parameters = InferenceParameters.empty()
            .withMessages(
                listOf(
                    ChatMessage("system", systemPrompt),
                    ChatMessage("user", userPrompt)
                )
            )
            .withTemperature(0.15f)
            .withTopP(0.9f)
            .withRepeatPenalty(1.05f)
            .withNPredict(maxTokens)
            .withStopStrings("<|im_end|>", "<|endoftext|>", "<|eot_id|>")
            .withChatTemplateKwargs(mapOf("enable_thinking" to "false"))

        // Some GGUF files have no chat template (notably translation-only
        // models). Fall back to a raw completion instead of failing the page.
        val chatRaw = runCatching { model.chatCompleteText(parameters) }
            .onFailure { Log.w(TAG, "Chat completion failed, falling back to raw completion: ${it.message}") }
            .getOrDefault("")

        val chatCleaned = sanitizeInferenceOutput(chatRaw)
        if (chatCleaned.isNotBlank()) return chatCleaned

        Log.w(TAG, "Chat completion was empty; retrying with raw completion prompt")
        val rawParameters = InferenceParameters.empty()
            .withPrompt("$systemPrompt\n\n$userPrompt\n<|1|>")
            .withTemperature(0.15f)
            .withTopP(0.9f)
            .withRepeatPenalty(1.05f)
            .withNPredict(maxTokens)
            .withStopStrings("<|im_end|>", "<|endoftext|>", "<|eot_id|>")
        val raw = runCatching { model.complete(rawParameters) }
            .onFailure { Log.e(TAG, "Raw completion failed: ${it.message}", it) }
            .getOrDefault("")

        return sanitizeInferenceOutput(raw)
    }

    private fun sanitizeInferenceOutput(raw: String): String {
        return raw
            .replace(
                Regex("(?s)<(?:think|thought)>.*?</(?:think|thought)>"),
                ""
            )
            .replace(Regex("(?s)Thinking Process:.*?(?=\\n\\s*\\d+[:.)]|$)"), "")
            .replace(Regex("<\\|(?:im_end|endoftext|eot_id|im_start)\\|>"), "")
            .trim()
    }
}
