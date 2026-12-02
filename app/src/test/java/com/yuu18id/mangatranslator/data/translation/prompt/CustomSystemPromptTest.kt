package com.yuu18id.mangatranslator.data.translation.prompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSystemPromptTest {

    @Test
    fun `custom prompt replaces the default persona and resolves target placeholder`() {
        val custom = "You are a pirate. Translate everything into {target_lang}."
        val prompt = LlmPromptConfig.getSystemPrompt("Indonesian", custom)
        assertTrue(prompt.contains("Translate everything into Indonesian."))
        assertFalse(prompt.contains("{target_lang}"))
        assertFalse(prompt.contains("expert manga and comic dialogue translator"))
    }

    @Test
    fun `custom prompt resolves source language placeholders`() {
        val custom = "Translate from {source_lang} to {target}: keep slang."
        val prompt = LlmPromptConfig.getSystemPrompt("Indonesian", custom, "Japanese")
        assertEquals("Translate from Japanese to Indonesian: keep slang.", prompt)
    }

    @Test
    fun `missing source language resolves to auto-detect`() {
        val prompt = LlmPromptConfig.getSystemPrompt("English", "From {source} into {target}.", null)
        assertEquals("From Auto-detect into English.", prompt)
    }

    @Test
    fun `blank or disabled custom prompt falls back to the default template`() {
        val prompt = LlmPromptConfig.getSystemPrompt("Indonesian", "   ")
        assertTrue(prompt.contains("expert manga and comic dialogue translator"))
        assertTrue(prompt.contains("Indonesian"))
    }

    @Test
    fun `default template embeds the target language`() {
        val prompt = LlmPromptConfig.getSystemPrompt("Vietnamese", null)
        assertTrue(prompt.contains("Vietnamese"))
        assertFalse(prompt.contains("{target_lang}"))
    }
}
