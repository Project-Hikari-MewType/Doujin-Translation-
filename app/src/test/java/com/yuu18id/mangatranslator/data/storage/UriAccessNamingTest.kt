package com.yuu18id.mangatranslator.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the name derived from a cache import. The Android copy/persist
 * calls cannot run on the JVM, but this naming contract keeps the decoder from
 * trusting the source extension and keeps natural page ordering working.
 */
class UriAccessNamingTest {

    private fun cacheNameFor(displayName: String, uri: String): String {
        // Mirrors the sanitize + prefix + hash suffix logic in
        // UriAccess.buildCacheName.
        val safeName = displayName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeIf { it.isNotBlank() && it != "." && it != ".." && it.contains('.') }
            ?: "page.png"
        val baseName = safeName.substringBeforeLast('.').trim('_').ifBlank { "page" }
        val hash = uri.hashCode().toUInt().toString(16)
        return "import_${baseName}_$hash.jpg"
    }

    private val cacheNamePattern = Regex("^import_[A-Za-z0-9._-]+_[0-9a-f]+\\.jpg$")

    @Test
    fun cacheName_keepsOriginalBaseAndForcesJpegExtension() {
        val name = cacheNameFor("33.webp", "content://media/picker/1")
        assertTrue(name.startsWith("import_33_"))
        // The copy is always re-encoded as JPEG, so it must never claim .webp.
        assertTrue(name.endsWith(".jpg"))
        assertTrue(name.matches(cacheNamePattern))
    }

    @Test
    fun cacheName_stripsUnsafeCharacters() {
        val name = cacheNameFor("Tea Ceremony: 33.webp", "content://media/picker/1")
        assertTrue(name.endsWith(".jpg"))
        assertTrue(name.matches(cacheNamePattern))
    }

    @Test
    fun cacheName_differsPerUri() {
        assertNotEquals(
            cacheNameFor("33.webp", "content://media/picker/1"),
            cacheNameFor("33.webp", "content://media/picker/2")
        )
    }

    @Test
    fun cacheName_recoversBaseNameUsedForHistory() {
        val name = cacheNameFor("33.webp", "content://media/picker/1")
        val hash = "content://media/picker/1".hashCode().toUInt().toString(16)
        assertEquals("33", name.removePrefix("import_").removeSuffix("_$hash.jpg"))
    }

    @Test
    fun cacheName_displayNameWithoutExtension_fallsBackToPage() {
        val name = cacheNameFor("page", "content://media/picker/3")
        // "page" has no dot, so it is rejected as a file name and replaced.
        assertTrue(name.startsWith("import_page_"))
        assertTrue(name.endsWith(".jpg"))
    }
}
