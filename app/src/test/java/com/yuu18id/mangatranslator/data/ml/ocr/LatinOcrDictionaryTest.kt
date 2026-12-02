package com.yuu18id.mangatranslator.data.ml.ocr

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatinOcrDictionaryTest {

    @Test
    fun `Latin OCR dictionary has one entry per model class`() {
        val dictionaryFile = File("src/main/assets/models/latin_ocr_dict.txt")
        assertTrue("Latin OCR dictionary is missing", dictionaryFile.exists())

        val tokens = dictionaryFile.readLines()
        // The PP-OCRv5 Latin model outputs 838 classes: blank + 836 characters + space.
        assertEquals(838, tokens.size)
        assertEquals("<PAD>", tokens[0])
        assertEquals("0", tokens[1])
        assertEquals("é", tokens[104])
        assertEquals(" ", tokens[837])
    }
}
