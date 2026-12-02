package com.yuu18id.mangatranslator.data.ml.ocr

import com.yuu18id.mangatranslator.domain.model.OcrType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatinServerOcrDictionaryTest {

    @Test
    fun `Server OCR dictionary has one blank plus 18383 PP-OCRv5 classes`() {
        val dictionaryFile = File("src/main/assets/models/latin_ocr_server_dict.txt")
        assertTrue("Server Latin OCR dictionary is missing", dictionaryFile.exists())

        val tokens = dictionaryFile.readLines()
        // PP-OCRv5 server classifier outputs 18384 classes: blank + 18383 entries.
        assertEquals(18384, tokens.size)
        assertEquals("<PAD>", tokens[0])
        assertEquals("\u3000", tokens[1])
    }

    @Test
    fun `Server Latin OCR dictionary covers English letters`() {
        val tokens = File("src/main/assets/models/latin_ocr_server_dict.txt").readLines().toSet()
        for (ch in "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789") {
            assertTrue("Missing '$ch' in server OCR dictionary", ch.toString() in tokens)
        }
    }

    @Test
    fun `Server Latin OCR is selectable as an OCR type`() {
        assertTrue("OCR_LATIN_SERVER must be available in Settings", OcrType.OCR_LATIN_SERVER in OcrType.values())
    }
}
