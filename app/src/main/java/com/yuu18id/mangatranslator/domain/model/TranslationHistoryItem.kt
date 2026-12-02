package com.yuu18id.mangatranslator.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class TranslationHistoryItem(
    val id: Long,
    val thumbnailPath: String,
    val resultPath: String,
    /** Null means the source language was auto-detected by the translation engine. */
    val sourceLang: Language?,
    val targetLang: Language,
    val translatorType: TranslatorType,
    val textBlockCount: Int,
    val timestamp: Long,
    val processingTimeMs: Long,
    val inpaintedPath: String? = null,
    val blocksJsonPath: String? = null,
    val batchId: String? = null,
    val batchName: String? = null,
    val pageIndex: Int = 0
)
