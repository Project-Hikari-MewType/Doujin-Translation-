package com.yuu18id.mangatranslator.domain.model

import androidx.annotation.StringRes
import com.yuu18id.mangatranslator.R

enum class OcrType(@StringRes val titleResId: Int, val displayName: String) {
    OCR_48PX_CTC(R.string.ocr_engine_ctc, "48px CTC OCR"),
    OCR_LATIN_CTC(R.string.ocr_engine_latin, "Latin OCR (PP-OCRv5)"),
    OCR_LATIN_COMIC_CTC(R.string.ocr_engine_latin_comic, "Latin Comic OCR (PP-OCRv5 Comic)"),
    OCR_LATIN_SERVER(R.string.ocr_engine_latin_server, "Latin OCR Server (High Accuracy)"),
    MANGA_OCR(R.string.ocr_engine_manga_ocr, "Manga-OCR (ViT + RoBERTa)");

    companion object {
        val OCR_48PX = OCR_48PX_CTC
        val OCR_32PX = OCR_48PX_CTC
    }
}
