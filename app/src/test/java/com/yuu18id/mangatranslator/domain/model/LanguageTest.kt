package com.yuu18id.mangatranslator.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageTest {

    @Test
    fun `Latin-script languages use the Latin OCR path`() {
        val latinLanguages = listOf(
            Language.ENG,
            Language.FRA,
            Language.DEU,
            Language.ESP,
            Language.IND,
            Language.ITA,
            Language.POR,
            Language.VIE,
            Language.TUR,
            Language.POL,
            Language.NLD,
            Language.CSY,
            Language.HUN,
            Language.SWE,
            Language.ROM,
            Language.HRV
        )

        latinLanguages.forEach { language ->
            assertTrue("$language should be detected as Latin script", language.isLatinScript)
        }
    }

    @Test
    fun `non-Latin languages do not use the Latin OCR path`() {
        listOf(
            Language.JPN,
            Language.CHS,
            Language.CHT,
            Language.KOR,
            Language.RUS,
            Language.UKR,
            Language.ARA,
            Language.THA,
            Language.ELL
        ).forEach { language ->
            assertFalse("$language should not be detected as Latin script", language.isLatinScript)
        }
    }

    @Test
    fun `right-to-left languages match comic reading order`() {
        listOf(Language.JPN, Language.CHS, Language.CHT, Language.ARA).forEach {
            assertTrue("$it should be right-to-left", it.isRightToLeft)
        }

        listOf(Language.ENG, Language.KOR, Language.FRA).forEach {
            assertFalse("$it should not be right-to-left", it.isRightToLeft)
        }
    }
}
