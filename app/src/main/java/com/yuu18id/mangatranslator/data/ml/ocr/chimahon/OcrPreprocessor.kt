package com.yuu18id.mangatranslator.data.ml.ocr.chimahon

/**
 * Port of Mangatan's cleanOcrText replacement engine.
 * Standardizes punctuation sequences without touching whitespace or newlines.
 */
object OcrPreprocessor {

    private val COMPLEX_PUNCTUATION_REGEX = Regex("[!?\\.\\u2026\\u22EE\\uff0e\\uff1f\\uff01\\uff65]{2,}")
    private const val KATAKANA_MIDDLE_DOTS = "･･･"

    /**
     * Collapses 2+ sequences of punctuation into a single standard character.
     * Priority: Ellipsis > Question Mark > Exclamation Mark.
     */
    fun clean(text: String?): String {
        if (text.isNullOrBlank()) return text ?: ""

        // 1. Replace 2+ sequences of punctuation
        val flattened = text.replace(COMPLEX_PUNCTUATION_REGEX) { matchResult ->
            val match = matchResult.value
            val isEllipsis = match.contains('.') ||
                match.contains('\u2026') ||
                match.contains('\u22EE') ||
                match.contains('\uff0e') ||
                match.contains('\uff65')

            if (isEllipsis) {
                "…"
            } else if (match.contains('?') || match.contains('\uff1f')) {
                "?"
            } else {
                "!"
            }
        }

        // 2. Replace the specific katakana triple dot sequence
        return flattened.replace(KATAKANA_MIDDLE_DOTS, "…")
    }
}

/** Lightweight EngineLine construction helpers shared by the local OCR engines. */
private val CJ_TEXT_REGEX = Regex("[\\u3041-\\u3096\\u30A1-\\u30FA\\u4E01-\\u9FFF]")
private val KANJI_TEXT_REGEX = Regex("[\\u4E00-\\u9FFF]")

fun buildEngineLine(
    text: String,
    bbox: NormalizedBBox,
    writingDirection: WritingDirection?,
    language: OcrLanguage,
    charSpans: List<Float>? = null,
): EngineLine {
    val cleanedText = OcrPreprocessor.clean(text)
    val normalizedText = CJ_TEXT_REGEX.findAll(cleanedText).map { it.value }.joinToString("")
    val hasJpText = normalizedText.isNotEmpty()
    val hasKanji = hasJpText && KANJI_TEXT_REGEX.containsMatchIn(normalizedText)
    val charCount = cleanedText.length.coerceAtLeast(1)
    val dimension = if (writingDirection == WritingDirection.TTB) bbox.height else bbox.width
    val characterSize = dimension / charCount
    val alignedSpans = charSpans?.takeIf { it.size == cleanedText.length * 2 }
    return EngineLine(
        text = cleanedText,
        bbox = bbox,
        writingDirection = writingDirection,
        characterSize = characterSize,
        hasJpText = hasJpText,
        hasKanji = hasKanji,
        rotation = bbox.rotation,
        charSpans = alignedSpans,
    )
}
