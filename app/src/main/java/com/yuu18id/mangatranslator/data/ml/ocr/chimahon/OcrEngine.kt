package com.yuu18id.mangatranslator.data.ml.ocr.chimahon

interface OcrEngine {
    val name: String
    suspend fun recognize(bytes: ByteArray, language: OcrLanguage): List<EngineLine>
}
