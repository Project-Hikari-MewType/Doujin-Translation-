package com.yuu18id.mangatranslator.domain.subtitle

/**
 * Pure-text subtitle parsing for the subtitle translator screen.
 *
 * Only cue text is exposed to the translator. Timing lines, cue numbers,
 * ASS style fields, section headers and ASS override tags are kept verbatim so
 * the exported file is still a valid `.srt`, `.ass`, `.ssa` or `.vtt` file.
 *
 * This class has no Android dependency on purpose so it can be unit tested.
 */
object SubtitleCueParser {

    data class Cue(
        /** Zero-based line index in the source file. */
        val line: Int,
        /** Untouched leading part of the line: ASS fields and override tags. */
        val prefix: String,
        /** Translation-ready text with ASS override tags removed. */
        val text: String
    )

    enum class Format { ASS, VTT, SRT, PLAIN }

    private data class Line(val content: String, val separator: String)

    private val assDialogue = Regex("""^\s*(?i:dialogue)\s*:""")
    private val assSectionEvents = Regex("""^\s*\[\s*events\s*]\s*$""", RegexOption.IGNORE_CASE)
    private val assLeadingTags = Regex("""^(?:\s*\{[^}]*})+""")
    private val assInlineTags = Regex("""\{[^}]*}""")
    private val srtTiming = Regex(
        """^\s*(?:\d{1,3}:)?\d{1,3}:\d{2}[,.]\d{1,3}\s*-->\s*\S"""
    )
    private val cueNumber = Regex("""^\s*\d{1,6}\s*$""")
    private val vttBlockKeyword = Regex("""^\s*(?i:(note|style|region))\b""")

    /** Detects the subtitle flavour from the file content. */
    fun detectFormat(source: String): Format {
        val lines = splitLines(source)
        val first = lines.firstOrNull { it.content.isNotBlank() }?.content?.trim().orEmpty()
        if (first.startsWith("WEBVTT", ignoreCase = true)) return Format.VTT
        if (lines.any { assSectionEvents.matches(it.content) } ||
            lines.any { assDialogue.containsMatchIn(it.content) }
        ) {
            return Format.ASS
        }
        if (lines.any { srtTiming.containsMatchIn(it.content) }) return Format.SRT
        return Format.PLAIN
    }

    /**
     * Collects every line whose text should be translated. Markup lines are
     * intentionally absent from the result so they are never sent to a model.
     */
    fun extractCues(source: String): List<Cue> {
        val lines = splitLines(source)
        val format = detectFormat(source)
        val cues = mutableListOf<Cue>()

        var index = 0
        while (index < lines.size) {
            val content = lines[index].content
            val trimmed = content.trim()

            if (trimmed.isEmpty()) {
                index++
                continue
            }

            when (format) {
                Format.ASS -> {
                    // Only Dialogue lines carry translatable text. Comment,
                    // Picture, Sound, Movie, Command and style declarations are
                    // left untouched.
                    if (assDialogue.containsMatchIn(content)) {
                        val cue = assCue(index, content)
                        if (cue != null) cues += cue
                    }
                }

                Format.SRT, Format.VTT -> {
                    if (srtTiming.containsMatchIn(content)) {
                        index++
                        continue
                    }
                    if (format == Format.VTT) {
                        if (trimmed.startsWith("WEBVTT", ignoreCase = true)) {
                            index++
                            continue
                        }
                        if (vttBlockKeyword.containsMatchIn(content)) {
                            // NOTE / STYLE / REGION blocks run until the next blank line.
                            index++
                            while (index < lines.size && lines[index].content.isNotBlank()) index++
                            continue
                        }
                    }
                    if (isCueIdentifier(lines, index, format)) {
                        index++
                        continue
                    }
                    cues += plainCue(index, content)
                }

                Format.PLAIN -> cues += plainCue(index, content)
            }

            index++
        }

        return cues
    }

    /**
     * Rebuilds the file with translated cue text. Lines without a translation,
     * as well as every markup line, keep their original content and line ending.
     */
    fun merge(source: String, translations: Map<Int, String>): String {
        if (translations.isEmpty()) return source

        val cues = extractCues(source).associateBy { it.line }
        val lines = splitLines(source)

        return buildString {
            lines.forEachIndexed { index, line ->
                val replacement = translations[index]?.trim()
                val cue = cues[index]
                if (cue != null && !replacement.isNullOrEmpty()) {
                    append(cue.prefix)
                    append(replacement)
                } else {
                    append(line.content)
                }
                append(line.separator)
            }
        }
    }

    private fun assCue(lineIndex: Int, content: String): Cue? {
        // A dialogue line has ten comma separated fields; the text is the last
        // one. Commas inside the text must not be mistaken for field breaks.
        val fieldStart = content.indexOf(':')
        if (fieldStart == -1) return null
        val textStart = indexOfNth(content, ',', from = fieldStart + 1, nth = 9)
        if (textStart == -1) return null

        val rawText = content.substring(textStart + 1)
        val leading = assLeadingTags.find(rawText)?.value.orEmpty()
        val clean = rawText.substring(leading.length)
            .replace(assInlineTags, "")
            .replace("\\N", " ")
            .replace("\\n", " ")
            .replace("\\h", " ")
            .trim()

        if (clean.isEmpty()) return null
        return Cue(lineIndex, content.substring(0, textStart + 1) + leading, clean)
    }

    private fun plainCue(lineIndex: Int, content: String): Cue {
        val indent = content.takeWhile { it.isWhitespace() }
        return Cue(lineIndex, indent, content.trim())
    }

    private fun isCueIdentifier(lines: List<Line>, index: Int, format: Format): Boolean {
        // In SRT the cue starts with a bare number followed by the timing line.
        // In VTT an identifier is any text line immediately above the timing.
        return when (format) {
            Format.SRT -> cueNumber.matches(lines[index].content) &&
                nextNonBlank(lines, index)?.let { srtTiming.containsMatchIn(it.content) } == true

            Format.VTT -> lines.getOrNull(index + 1)
                ?.let { srtTiming.containsMatchIn(it.content) } == true

            Format.ASS, Format.PLAIN -> false
        }
    }

    private fun nextNonBlank(lines: List<Line>, index: Int): Line? {
        for (i in index + 1 until lines.size) {
            if (lines[i].content.isNotBlank()) return lines[i]
        }
        return null
    }

    private fun indexOfNth(text: String, char: Char, from: Int, nth: Int): Int {
        var found = 0
        var index = from
        while (index < text.length) {
            if (text[index] == char) {
                found++
                if (found == nth) return index
            }
            index++
        }
        return -1
    }

    /** Splits text into lines while keeping the original line endings. */
    private fun splitLines(source: String): List<Line> {
        val lines = mutableListOf<Line>()
        var start = 0
        var index = 0
        while (index < source.length) {
            val char = source[index]
            if (char == '\r' || char == '\n') {
                val separatorLength =
                    if (char == '\r' && index + 1 < source.length && source[index + 1] == '\n') 2 else 1
                lines += Line(
                    source.substring(start, index),
                    source.substring(index, index + separatorLength)
                )
                index += separatorLength
                start = index
            } else {
                index++
            }
        }
        if (start < source.length) lines += Line(source.substring(start), "")
        return lines
    }
}
