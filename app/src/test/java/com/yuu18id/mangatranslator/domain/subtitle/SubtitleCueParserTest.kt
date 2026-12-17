package com.yuu18id.mangatranslator.domain.subtitle

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleCueParserTest {

    @Test
    fun srt_round_trip_preserves_timing_and_numbers() {
        val source = """
            1
            00:00:01,000 --> 00:00:03,000
            Konnichiwa sekai

            2
            00:00:04,000 --> 00:00:06,000
            Watashi wa Soni desu.
            """.trimIndent()

        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(2, cues.size)
        assertEquals(2, cues[0].line)
        assertEquals(6, cues[1].line)
        assertEquals("Konnichiwa sekai", cues[0].text)
        assertEquals("Watashi wa Soni desu.", cues[1].text)

        val merged = SubtitleCueParser.merge(
            source,
            mapOf(2 to "Hello world", 6 to "I am Soni.")
        )
        assertEquals(
            """
                1
                00:00:01,000 --> 00:00:03,000
                Hello world

                2
                00:00:04,000 --> 00:00:06,000
                I am Soni.
                """.trimIndent(),
            merged
        )
    }

    @Test
    fun srt_bare_number_followed_by_timing_is_not_translated() {
        val source = "5\n00:00:01,000 --> 00:00:03,000\nhello\n"
        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(1, cues.size)
        assertEquals("hello", cues.first().text)

        val merged = SubtitleCueParser.merge(source, mapOf(cues.first().line to "hi"))
        assertEquals("5\n00:00:01,000 --> 00:00:03,000\nhi\n", merged)
    }

    @Test
    fun crlf_preserved() {
        val source = "1\r\n00:00:01,000 --> 00:00:02,000\r\nhello\r\n"
        val merged = SubtitleCueParser.merge(source, mapOf(2 to "hi"))
        assertEquals("1\r\n00:00:01,000 --> 00:00:02,000\r\nhi\r\n", merged)
    }

    @Test
    fun ass_keeps_fields_and_translates_only_text() {
        val source = """
            [Script Info]
            ScriptType: v4.00+

            [V4 Styles]
            Format: Name, Fontname, Fontsize
            Style: Default,Arial,20

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,{\i1}Konnichiwa,{\i0} sekai
            Comment: 0,0:00:05.00,0:00:07.00,Default,,0,0,0,,jangan diterjemah
            """.trimIndent()

        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(1, cues.size)
        assertEquals(
            "Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,{\\i1}",
            cues[0].prefix
        )
        assertEquals("Konnichiwa, sekai", cues[0].text)

        val merged = SubtitleCueParser.merge(source, mapOf(cues[0].line to "Halo, dunia"))
        assertTrue(
            merged.contains(
                "Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,{\\i1}Halo, dunia"
            )
        )
        // Comment line and headers must stay intact.
        assertTrue(merged.contains("Comment: 0,0:00:05.00,0:00:07.00,Default,,0,0,0,,jangan diterjemah"))
        assertTrue(merged.contains("ScriptType: v4.00+"))
    }

    @Test
    fun ass_dialogue_with_comma_in_text_split_at_last_field() {
        val source = "Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hello, world!"
        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(1, cues.size)
        assertEquals("Hello, world!", cues[0].text)
    }

    @Test
    fun vtt_blocks_and_identifiers_preserved() {
        val source = """
            WEBVTT

            NOTE this comment is not translated

            1
            00:00:01.000 --> 00:00:03.000
            Hello world

            00:00:04.000 --> 00:00:06.000 align:start position:10%
            Two lines
            here
            """.trimIndent()

        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(3, cues.size)
        assertEquals(6, cues[0].line)
        assertEquals("Hello world", cues[0].text)
        assertEquals("Two lines", cues[1].text)
        assertEquals("here", cues[2].text)

        val merged = SubtitleCueParser.merge(
            source,
            mapOf(6 to "Halo dunia", 9 to "Dua baris", 10 to "di sini")
        )
        assertTrue(merged.contains("WEBVTT"))
        assertTrue(merged.contains("NOTE this comment is not translated"))
        assertTrue(merged.contains("00:00:01.000 --> 00:00:03.000"))
        assertTrue(merged.contains("1\n00:00:01.000"))
        assertTrue(merged.contains("align:start position:10%"))
        assertTrue(merged.contains("00:00:04.000 --> 00:00:06.000 align:start position:10%"))
        assertTrue(merged.contains("Halo dunia"))
        assertTrue(merged.contains("Dua baris"))
        assertTrue(merged.contains("di sini"))
    }

    @Test
    fun plain_text_translates_every_nonblank_line() {
        val source = "Note: this is dialogue, not a header.\nLine two\n\nLine four"
        val cues = SubtitleCueParser.extractCues(source)
        assertEquals(3, cues.size)
        assertEquals("Note: this is dialogue, not a header.", cues[0].text)
        assertEquals("Line two", cues[1].text)
        assertEquals("Line four", cues[2].text)
    }

    @Test
    fun empty_source_returns_empty_cues_and_source_unchanged() {
        assertTrue(SubtitleCueParser.extractCues("").isEmpty())
        assertEquals("abc", SubtitleCueParser.merge("abc", emptyMap()))
    }

    private fun assertTrue(condition: Boolean) = org.junit.Assert.assertTrue(condition)
}
