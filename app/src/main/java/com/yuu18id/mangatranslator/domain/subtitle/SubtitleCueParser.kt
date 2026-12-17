package com.yuu18id.mangatranslator.domain.subtitle

/**
 * Pure-text subtitle parsing for the subtitle translator screen.
 *
 * Only cue text is exposed to the translator. Timing lines, cue numbers,
 * ASS style fields, section headers and ASS override tags are kept verbatim so
 * the exported file is still a valid `.srt`, `.ass`, `.ssa` or `.vtt` file.
 *
 * Deliberately dependency free: no Android types and no regular expressions.
 * Compiling patterns inside a Kotlin `object` initializer is fragile on Android
 * (a rejection there surfaces as an opaque `ExceptionInInitializerError` on the
 * first file open), so all matching is done with plain string operations.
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

    private const val DIALOGUE_KEYWORD = "dialogue"
    private const val EVENTS_SECTION = "[Events]"

    /** Detects the subtitle flavour from the file content. */
    fun detectFormat(source: String): Format {
        val lines = splitLines(source)
        val first = lines.firstOrNull { it.content.isNotBlank() }?.content?.trim().orEmpty()
        if (first.startsWith("WEBVTT", ignoreCase = true)) return Format.VTT
        if (lines.any { isEventsSection(it.content) || dialogueFieldStart(it.content) != -1 }) {
            return Format.ASS
        }
        if (lines.any { isTimingLine(it.content) }) return Format.SRT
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
            if (content.isBlank()) {
                index++
                continue
            }

            when (format) {
                Format.ASS -> {
                    // Only Dialogue lines carry translatable text. Comment,
                    // Picture, Sound, Movie, Command and style declarations are
                    // left untouched.
                    assCue(index, content)?.let { cues += it }
                }

                Format.SRT, Format.VTT -> {
                    if (isTimingLine(content)) {
                        index++
                        continue
                    }
                    if (format == Format.VTT) {
                        val trimmed = content.trimStart()
                        if (trimmed.startsWith("WEBVTT", ignoreCase = true)) {
                            index++
                            continue
                        }
                        if (isVttBlockKeyword(trimmed)) {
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
        val fieldStart = dialogueFieldStart(content)
        if (fieldStart == -1) return null
        val textStart = indexOfNth(content, ',', fieldStart, 9)
        if (textStart == -1) return null

        val rawText = content.substring(textStart + 1)
        val leading = leadingTags(rawText)
        val clean = stripTags(rawText.substring(leading.length))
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

    private fun isCueIdentifier(lines: List<Line>, index: Int, format: Format): Boolean =
        when (format) {
            // In SRT the cue starts with a bare number followed by the timing line.
            Format.SRT -> isCueNumber(lines[index].content) &&
                nextNonBlank(lines, index)?.let { isTimingLine(it.content) } == true

            // In VTT an identifier is any text line immediately above the timing.
            Format.VTT -> lines.getOrNull(index + 1)
                ?.let { isTimingLine(it.content) } == true

            Format.ASS, Format.PLAIN -> false
        }

    private fun nextNonBlank(lines: List<Line>, index: Int): Line? {
        for (i in index + 1 until lines.size) {
            if (lines[i].content.isNotBlank()) return lines[i]
        }
        return null
    }

    /** Index of `:` ending a `Dialogue` keyword, or -1 when the line is not one. */
    private fun dialogueFieldStart(line: String): Int {
        var index = skipWhitespace(line, 0)
        if (!line.startsWith(DIALOGUE_KEYWORD, index, ignoreCase = true)) return -1
        index += DIALOGUE_KEYWORD.length
        index = skipWhitespace(line, index)
        if (index >= line.length || line[index] != ':') return -1
        return index + 1
    }

    private fun isEventsSection(line: String): Boolean =
        line.trim().equals(EVENTS_SECTION, ignoreCase = true)

    /**
     * Matches `HH:MM:SS,mmm --> HH:MM:SS,mmm` (SRT), `MM:SS.mmm --> ...` and
     * WebVTT variants with cue settings after the right hand timestamp.
     */
    private fun isTimingLine(line: String): Boolean {
        val arrow = line.indexOf("-->")
        if (arrow <= 0) return false
        val left = line.substring(0, arrow).trim()
        val right = line.substring(arrow + 3).trimStart()
        if (right.isEmpty() || !right[0].isDigit()) return false
        return isTimestamp(left)
    }

    private fun isTimestamp(value: String): Boolean {
        if (value.isEmpty()) return false
        val parts = value.split(':')
        if (parts.size !in 2..3) return false

        val last = parts.last()
        var separator = -1
        for (i in last.indices) {
            if (last[i] == ',' || last[i] == '.') {
                separator = i
                break
            }
        }
        if (separator <= 0 || separator == last.length - 1) return false

        val seconds = last.substring(0, separator)
        val fraction = last.substring(separator + 1)
        if (seconds.isEmpty() || !seconds.all { it.isDigit() }) return false
        if (!fraction.all { it.isDigit() }) return false

        return parts.dropLast(1).all { part ->
            part.isNotEmpty() && part.all { it.isDigit() }
        }
    }

    private fun isCueNumber(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.isNotEmpty() && trimmed.length <= 6 && trimmed.all { it.isDigit() }
    }

    private fun isVttBlockKeyword(trimmedStart: String): Boolean =
        startsWithWord(trimmedStart, "note") ||
            startsWithWord(trimmedStart, "style") ||
            startsWithWord(trimmedStart, "region")

    private fun startsWithWord(text: String, word: String): Boolean {
        if (!text.startsWith(word, ignoreCase = true)) return false
        if (text.length == word.length) return true
        val next = text[word.length]
        return !next.isLetterOrDigit()
    }

    /** Leading `{...}` override tags of an ASS text field, spaces preserved. */
    private fun leadingTags(text: String): String {
        var index = 0
        var end = 0
        while (true) {
            while (index < text.length && text[index].isWhitespace()) index++
            if (index >= text.length || text[index] != '{') break
            val close = text.indexOf('}', index + 1)
            if (close == -1) break
            index = close + 1
            end = index
        }
        return text.substring(0, end)
    }

    /** Removes inline `{...}` override tags from ASS text. */
    private fun stripTags(text: String): String {
        val output = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            if (text[index] == '{') {
                val close = text.indexOf('}', index + 1)
                if (close != -1) {
                    index = close + 1
                    continue
                }
            }
            output.append(text[index])
            index++
        }
        return output.toString()
    }

    private fun skipWhitespace(text: String, from: Int): Int {
        var index = from
        while (index < text.length && text[index].isWhitespace()) index++
        return index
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
