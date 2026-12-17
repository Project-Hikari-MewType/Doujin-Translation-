package com.yuu18id.mangatranslator.domain.usecase

import android.graphics.RectF
import com.yuu18id.mangatranslator.data.ml.OnnxModelManager
import com.yuu18id.mangatranslator.data.translation.TranslatorFactory
import com.yuu18id.mangatranslator.domain.model.TextBlock
import com.yuu18id.mangatranslator.domain.model.TranslatorConfig
import com.yuu18id.mangatranslator.domain.model.TranslatorType
import com.yuu18id.mangatranslator.domain.subtitle.SubtitleCueParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Subtitle file translation.
 *
 * Only cue text is sent to the translator; timing lines, cue numbers, ASS
 * style fields and other markup are kept byte-for-byte in the exported file
 * (see [SubtitleCueParser]). This makes the feature safe to use as a plain
 * text editor, including with local/offline models.
 */
@Singleton
class TranslateSubtitleUseCase @Inject constructor(
    private val translatorFactory: TranslatorFactory,
    private val onnxModelManager: OnnxModelManager
) {
    companion object {
        private const val CHUNK_SIZE = 8
    }

    fun extractCues(source: String): List<SubtitleCueParser.Cue> =
        SubtitleCueParser.extractCues(source)

    suspend fun translate(
        source: String,
        config: TranslatorConfig,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): String {
        val cues = extractCues(source)
        if (cues.isEmpty()) return source

        if (config.translatorType == TranslatorType.NONE) {
            throw IllegalArgumentException("Pilih penyedia terjemahan di Settings terlebih dahulu.")
        }

        return withContext(Dispatchers.Default) {
            // Manga-OCR sessions are unrelated here, but release them when the
            // user chose Local AI so the GGUF model gets all available RAM.
            if (config.translatorType == TranslatorType.LOCAL_LLM) {
                onnxModelManager.releaseHeavySessions()
            }

            val translator = translatorFactory.getTranslator(config.translatorType)
            if (!translator.isAvailable()) {
                throw IllegalStateException(
                    "Penyedia terjemahan tidak tersedia. Periksa pengaturan atau kunci API."
                )
            }

            val chunks = cues.chunked(CHUNK_SIZE)
            val translations = mutableMapOf<Int, String>()

            chunks.forEachIndexed { chunkIndex, chunk ->
                val first = chunkIndex * CHUNK_SIZE + 1
                val last = first + chunk.size - 1
                onProgress(
                    chunkIndex.toFloat() / chunks.size,
                    "Menerjemahkan subtitle $first-$last dari ${cues.size} baris..."
                )

                val blocks = chunk.map { cue ->
                    TextBlock(
                        lines = emptyList(),
                        text = cue.text,
                        boundingBox = RectF(0f, 0f, 0f, 0f)
                    )
                }

                val result = try {
                    translator.translate(blocks, config)
                } catch (t: Throwable) {
                    throw IllegalStateException(
                        "Terjemahan gagal pada subtitle baris $first-$last. " +
                            (t.message ?: t.javaClass.simpleName),
                        t
                    )
                }

                chunk.forEachIndexed { index, cue ->
                    val text = result.getOrNull(index)?.translatedText
                    if (!text.isNullOrBlank()) translations[cue.line] = text
                }
            }

            if (translations.size < cues.size) {
                onProgress(
                    1f,
                    "Selesai: ${translations.size} dari ${cues.size} baris diterjemahkan"
                )
            } else {
                onProgress(1f, "Subtitle selesai diterjemahkan")
            }

            SubtitleCueParser.merge(source, translations)
        }
    }
}
