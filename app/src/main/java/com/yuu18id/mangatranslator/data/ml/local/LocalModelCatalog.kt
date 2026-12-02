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
            id = "qwen2_5_3b",
            displayName = "Qwen2.5 3B Instruct (Balanced)",
            repoId = "bartowski/Qwen2.5-3B-Instruct-GGUF",
            fileName = "Qwen2.5-3B-Instruct-Q4_K_M.gguf",
            sizeBytes = 1_929_903_264L,
            minRamGb = 8,
            uncensored = false,
            recommended = false,
            description = "Strong multilingual instruction model with good context handling. A reliable general-purpose dialogue translator."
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
            id = "dolphin3_llama3_1_8b_abliterated",
            displayName = "Dolphin 3.0 Llama 3.1 8B Abliterated (Uncensored)",
            repoId = "mradermacher/Dolphin3.0-Llama3.1-8B-abliterated-GGUF",
            fileName = "Dolphin3.0-Llama3.1-8B-abliterated.Q4_K_M.gguf",
            sizeBytes = 4_920_746_784L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Llama 3.1 8B tuned for dialogue; handles mature/explicit content well. Fits ~8–12 GB RAM devices (Q4_K_M)."
        ),
        LocalModelInfo(
            id = "qwen3_4b_abliterated",
            displayName = "Qwen3 4B Abliterated (Uncensored, Strong)",
            repoId = "bartowski/mlabonne_Qwen3-4B-abliterated-GGUF",
            fileName = "mlabonne_Qwen3-4B-abliterated-Q4_K_M.gguf",
            sizeBytes = 2_497_280_544L,
            minRamGb = 8,
            uncensored = true,
            recommended = false,
            description = "Uncensored Qwen3 4B with the best translation quality here. Uses the most RAM; intended for 8 GB devices."
        ),
        LocalModelInfo(
            id = "huihui_qwen3_8b_abliterated",
            displayName = "Huihui Qwen3 8B Abliterated (Uncensored)",
            repoId = "mradermacher/Huihui-Qwen3-8B-abliterated-v2-GGUF",
            fileName = "Huihui-Qwen3-8B-abliterated-v2.Q4_K_M.gguf",
            sizeBytes = 5_027_780_352L,
            minRamGb = 16,
            uncensored = true,
            recommended = false,
            description = "Abliterated Qwen3 8B with strong multilingual translation quality and no refusals. Needs 16 GB RAM."
        ),
        LocalModelInfo(
            id = "sailor2_8b_chat_uncensored",
            displayName = "Sailor2-8B-Chat-Uncensored",
            repoId = "mradermacher/Sailor2-8B-Chat-Uncensored-i1-GGUF",
            fileName = "Sailor2-8B-Chat-Uncensored.i1-Q4_K_M.gguf",
            sizeBytes = 5_242_934_784L,
            minRamGb = 16,
            uncensored = true,
            recommended = false,
            description = "Uncensored Sailor2 8B chat model with strong multilingual and Japanese capabilities. No refusals on mature content. Needs 16 GB RAM."
        ),
        LocalModelInfo(
            id = "huihui_qwen3_8b_abliterated",
            displayName = "Huihui-Qwen3-8B-abliterated-v2",
            repoId = "mradermacher/Huihui-Qwen3-8B-abliterated-v2-GGUF",
            fileName = "Huihui-Qwen3-8B-abliterated-v2.Q4_K_M.gguf",
            sizeBytes = 5_027_780_352L,
            minRamGb = 16,
            uncensored = true,
            recommended = false,
            description = "Abliterated Qwen3 8B with strong multilingual translation quality and no refusals. Needs 16 GB RAM."
        ),
        LocalModelInfo(
            id = "gemma4_e4b_it_obliterated",
            displayName = "Gemma-4-E4B-it-OBLITERATED",
            repoId = "Abiray/gemma-4-E4B-it-OBLITERATED-GGUF",
            fileName = "gemma-4-E4B-it-obliterated-Q4_K_M.gguf",
            sizeBytes = 5_302_272_192L,
            minRamGb = 16,
            uncensored = true,
            recommended = false,
            description = "Uncensored Gemma 4 E4B-it with the refusal direction removed. Excellent instruction following for dialogue. Needs 16 GB RAM."
        ),
        LocalModelInfo(
            id = "llama3_1_8b_abliterated",
            displayName = "Llama 3.1 8B Instruct Abliterated (Uncensored)",
            repoId = "mlabonne/Meta-Llama-3.1-8B-Instruct-abliterated-GGUF",
            fileName = "meta-llama-3.1-8b-instruct-abliterated.Q4_K_M.gguf",
            sizeBytes = 4_920_734_784L,
            minRamGb = 16,
            uncensored = true,
            recommended = false,
            description = "Llama 3.1 8B Instruct with refusals abliterated out. Reliable multilingual translation, no moralizing. Needs 16 GB RAM."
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
            description = "Classic Dolphin uncensored 8B, long-standing NSFW/mature dialogue favourite. Reliable and refuses little. Fits ~8–12 GB RAM."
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
            description = "Abliterated Qwen2.5 7B with solid multilingual support for Japanese/Chinese/English dialogue. Fits ~8–12 GB RAM."
        ),
        LocalModelInfo(
            id = "mistral_nemo_12b_abliterated",
            displayName = "Mistral Nemo 12B Abliterated (Uncensored)",
            repoId = "mradermacher/Mistral-Nemo-Instruct-2407-abliterated-GGUF",
            fileName = "Mistral-Nemo-Instruct-2407-abliterated.Q4_K_M.gguf",
            sizeBytes = 7_477_207_968L,
            minRamGb = 12,
            uncensored = true,
            recommended = false,
            description = "Uncensored 12B with more capacity for long, nuanced dialogue and NSFW content. Benefits from 16 GB RAM; runs on 12 GB."
        ),
        LocalModelInfo(
            id = "gemma3_12b_abliterated",
            displayName = "Gemma 3 12B Abliterated (Uncensored)",
            repoId = "mlabonne/gemma-3-12b-it-abliterated-GGUF",
            fileName = "gemma-3-12b-it-abliterated.q4_k_m.gguf",
            sizeBytes = 7_300_778_336L,
            minRamGb = 12,
            uncensored = true,
            recommended = false,
            description = "Abliterated Gemma 3 12B with strong multilingual quality and no refusals. Best with 16 GB RAM; can run on 12 GB."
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
