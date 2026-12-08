package com.yuu18id.mangatranslator.data.ml.local

/**
 * A GGUF model that can be downloaded on demand from Hugging Face and run
 * on-device through llama.cpp.
 */
data class LocalModelInfo(
    val id: String,
    val displayName: String,
    val repoId: String,
    val fileName: String,
    val sizeBytes: Long,
    val minRamGb: Int,
    val uncensored: Boolean,
    val recommended: Boolean,
    val description: String
) {
    val downloadUrl: String
        get() = "https://huggingface.co/$repoId/resolve/main/$fileName"
}

object LocalModelCatalog {
    const val DEFAULT_MODEL_ID = "hy_mt_1_8b"

    val models: List<LocalModelInfo> = listOf(
        LocalModelInfo(
            id = "lfm2_5_1_2b_kimi_uncensored",
            displayName = "LFM2.5 1.2B Kimi Uncensored (Low RAM)",
            repoId = "mradermacher/LFM2.5-1.2B-Thinking-Kimi-V2-Heretic-Uncensored-DISTILL-GGUF",
            fileName = "LFM2.5-1.2B-Thinking-Kimi-V2-Heretic-Uncensored-DISTILL.Q4_K_M.gguf",
            sizeBytes = 730_896_640L,
            minRamGb = 6,
            uncensored = true,
            recommended = false,
            description = "Smallest uncensored model here, distilled from a Kimi-tuned dataset. Very low RAM and fast; best for devices with limited memory."
        ),
        LocalModelInfo(
            id = "sailor2_1b_chat",
            displayName = "Sailor2 1B Chat (Ultra Light, 4 GB RAM)",
            repoId = "bartowski/Sailor2-1B-Chat-GGUF",
            fileName = "Sailor2-1B-Chat-Q4_K_M.gguf",
            sizeBytes = 738_628_576L,
            minRamGb = 4,
            uncensored = false,
            recommended = false,
            description = "Smallest Sailor2 chat model. Multilingual (JA/ZH/SEA) and light enough for 4 GB devices. Good entry-level translator."
        ),
        LocalModelInfo(
            id = "hy_mt_1_8b",
            displayName = "HY-MT1.5 1.8B (Translation Specialist)",
            repoId = "tencent/HY-MT1.5-1.8B-GGUF",
            fileName = "HY-MT1.5-1.8B-Q4_K_M.gguf",
            sizeBytes = 1_133_080_512L,
            minRamGb = 6,
            uncensored = false,
            recommended = true,
            description = "Purpose-built translation model for 33 languages. Fast, low RAM, and the best fit for Japanese manga dialogue."
        ),
        LocalModelInfo(
            id = "dolphin3_llama3_2_3b",
            displayName = "Dolphin 3.0 Llama 3.2 3B (Uncensored)",
            repoId = "bartowski/Dolphin3.0-Llama3.2-3B-GGUF",
            fileName = "Dolphin3.0-Llama3.2-3B-Q4_K_M.gguf",
            sizeBytes = 2_019_382_400L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored instruction model. Handles mature, edgy, or violent manga dialogue without unnecessary refusals."
        ),
        LocalModelInfo(
            id = "translategemma_4b_it",
            displayName = "TranslateGemma 4B (55-Language Translator)",
            repoId = "mradermacher/translategemma-4b-it-GGUF",
            fileName = "translategemma-4b-it.Q4_K_M.gguf",
            sizeBytes = 2_489_909_760L,
            minRamGb = 8,
            uncensored = false,
            recommended = false,
            description = "Google TranslateGemma 4B, fine-tuned for 55-language translation. Very literal and accurate for manga dialogue, but not uncensored, so explicit lines may be softened. Runs through the raw-completion fallback on llama.cpp."
        ),
        LocalModelInfo(
            id = "qwen3_4b_abliterated",
            displayName = "Qwen3 4B Abliterated (Uncensored, Fast)",
            repoId = "bartowski/mlabonne_Qwen3-4B-abliterated-GGUF",
            fileName = "mlabonne_Qwen3-4B-abliterated-Q4_K_M.gguf",
            sizeBytes = 2_497_280_544L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Qwen3 4B, fast and light. Good multilingual quality for its size; fits 8 GB devices comfortably."
        ),
        LocalModelInfo(
            id = "sakura_1_5b_qwen2_5",
            displayName = "Sakura 1.5B (Light JP to ZH)",
            repoId = "SakuraLLM/Sakura-1.5B-Qwen2.5-v1.0-GGUF",
            fileName = "sakura-1.5b-qwen2.5-v1.0-fp16.gguf",
            sizeBytes = 3_560_416_256L,
            minRamGb = 6,
            uncensored = true,
            recommended = false,
            description = "SakuraLLM 1.5B, tuned for Japanese light-novel/galgame dialogue with adult content intact. fp16, light enough for 6 GB devices. Strongest when the target is Chinese."
        ),
        LocalModelInfo(
            id = "sakura_7b_qwen2_5",
            displayName = "SakuraLLM 7B (JP to ZH Specialist)",
            repoId = "SakuraLLM/Sakura-7B-Qwen2.5-v1.0-GGUF",
            fileName = "sakura-7b-qwen2.5-v1.0-iq4xs.gguf",
            sizeBytes = 4_250_298_208L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "SakuraLLM is fine-tuned for Japanese light-novel and galgame dialogue with adult content left intact. Best for Japanese doujin; strongest when the target is Chinese, but follows Indonesian instructions reasonably. Fits 8 GB RAM."
        ),
        LocalModelInfo(
            id = "qwen2_5_7b_abliterated",
            displayName = "Qwen2.5 7B Abliterated (Uncensored, Multilingual)",
            repoId = "mradermacher/Qwen2.5-7B-Instruct-abliterated-GGUF",
            fileName = "Qwen2.5-7B-Instruct-abliterated.Q4_K_M.gguf",
            sizeBytes = 4_683_074_560L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Abliterated Qwen2.5 7B with solid Japanese/Chinese/English support. Translates explicit dialogue into natural Indonesian. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "llama3_1_8b_abliterated",
            displayName = "Llama 3.1 8B Instruct Abliterated (Uncensored)",
            repoId = "mlabonne/Meta-Llama-3.1-8B-Instruct-abliterated-GGUF",
            fileName = "meta-llama-3.1-8b-instruct-abliterated.Q4_K_M.gguf",
            sizeBytes = 4_920_734_784L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Llama 3.1 8B Instruct with refusals abliterated out. Reliable multilingual translation, no moralizing. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "dolphin_2_9_llama3_8b",
            displayName = "Dolphin 2.9 Llama 3 8B (Uncensored, NSFW)",
            repoId = "bartowski/dolphin-2.9-llama3-8b-GGUF",
            fileName = "dolphin-2.9-llama3-8b-Q4_K_M.gguf",
            sizeBytes = 4_920_746_560L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Classic Dolphin uncensored 8B, long-standing NSFW/mature dialogue favourite. Reliable and refuses little. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "dolphin3_llama3_1_8b_abliterated",
            displayName = "Dolphin 3.0 Llama 3.1 8B Abliterated (Uncensored)",
            repoId = "mradermacher/Dolphin3.0-Llama3.1-8B-abliterated-GGUF",
            fileName = "Dolphin3.0-Llama3.1-8B-abliterated.Q4_K_M.gguf",
            sizeBytes = 4_920_746_784L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Llama 3.1 8B tuned for dialogue; handles mature/explicit content well. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "gemma4_e4b_it",
            displayName = "Gemma-4-E4B-it (Base Instruct)",
            repoId = "unsloth/gemma-4-E4B-it-GGUF",
            fileName = "gemma-4-E4B-it-Q4_K_M.gguf",
            sizeBytes = 4_977_171_584L,
            minRamGb = 8,
            uncensored = false,
            recommended = false,
            description = "Gemma 4 E4B-it base instruct model (non-obliterated). Strong multilingual instruction following. Fits 8 GB RAM."
        ),
        LocalModelInfo(
            id = "huihui_qwen3_8b_abliterated",
            displayName = "Huihui-Qwen3-8B-abliterated-v2 (Uncensored)",
            repoId = "mradermacher/Huihui-Qwen3-8B-abliterated-v2-GGUF",
            fileName = "Huihui-Qwen3-8B-abliterated-v2.Q4_K_M.gguf",
            sizeBytes = 5_027_780_352L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Abliterated Qwen3 8B with strong multilingual translation quality and no refusals. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "qwen3_8b_abliterated",
            displayName = "Qwen3 8B Abliterated (Uncensored, Strong)",
            repoId = "bartowski/mlabonne_Qwen3-8B-abliterated-GGUF",
            fileName = "mlabonne_Qwen3-8B-abliterated-Q4_K_M.gguf",
            sizeBytes = 5_027_784_288L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Abliterated Qwen3 8B with the strongest multilingual quality in the 8 GB class. Good at explicit doujin dialogue into Indonesian. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "sailor2_8b_chat_uncensored",
            displayName = "Sailor2-8B-Chat-Uncensored",
            repoId = "mradermacher/Sailor2-8B-Chat-Uncensored-i1-GGUF",
            fileName = "Sailor2-8B-Chat-Uncensored.i1-Q4_K_M.gguf",
            sizeBytes = 5_242_934_784L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Sailor2 8B tuned for Japanese/multilingual chat with no refusals on mature content. Fits 8-12 GB RAM."
        ),
        LocalModelInfo(
            id = "gemma4_e4b_it_obliterated",
            displayName = "Gemma-4-E4B-it-OBLITERATED",
            repoId = "Abiray/gemma-4-E4B-it-OBLITERATED-GGUF",
            fileName = "gemma-4-E4B-it-obliterated-Q4_K_M.gguf",
            sizeBytes = 5_302_272_192L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Gemma 4 E4B-it with the refusal direction removed. Efficient 4B-effective model with strong instruction following for dialogue. Fits 8-10 GB RAM."
        ),
        LocalModelInfo(
            id = "yi_1_5_9b_abliterated",
            displayName = "Yi 1.5 9B Abliterated (Uncensored, Chinese)",
            repoId = "mradermacher/Yi-1.5-9B-Chat-abliterated-GGUF",
            fileName = "Yi-1.5-9B-Chat-abliterated.Q4_K_M.gguf",
            sizeBytes = 5_328_958_944L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Abliterated 9B built for Chinese and English, with decent Japanese transfer. Best pick for Chinese (manhua) doujin into Indonesian. Fits 8-10 GB RAM."
        ),
        LocalModelInfo(
            id = "gemma2_9b_it_abliterated",
            displayName = "Gemma 2 9B Abliterated (Uncensored)",
            repoId = "bartowski/gemma-2-9b-it-abliterated-GGUF",
            fileName = "gemma-2-9b-it-abliterated-Q4_K_M.gguf",
            sizeBytes = 5_761_057_760L,
            minRamGb = 10,
            uncensored = true,
            recommended = false,
            description = "Abliterated Gemma 2 9B with strong multilingual quality and no refusals. Largest model kept for 10 GB devices."
        ),
        LocalModelInfo(
            id = "glm4_9b_abliterated",
            displayName = "GLM-4 9B Abliterated (Uncensored, Chinese)",
            repoId = "mradermacher/glm-4-9b-chat-abliterated-GGUF",
            fileName = "glm-4-9b-chat-abliterated.Q4_K_M.gguf",
            sizeBytes = 6_250_927_360L,
            minRamGb = 10,
            uncensored = true,
            recommended = false,
            description = "Abliterated GLM-4 9B optimized for Chinese and English chat with no refusals. Strong Chinese wording for manhua/manga dialogue. Fits 10 GB RAM."
        )
    )

    fun find(id: String?): LocalModelInfo =
        models.firstOrNull { it.id == id } ?: models.first()

    fun findOrNull(id: String?): LocalModelInfo? =
        models.firstOrNull { it.id == id }
}

sealed interface LocalModelState {
    data object NotDownloaded : LocalModelState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : LocalModelState {
        val progress: Float
            get() = if (totalBytes > 0) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    data class Downloaded(val bytes: Long) : LocalModelState
    data class Failed(val message: String) : LocalModelState
}
