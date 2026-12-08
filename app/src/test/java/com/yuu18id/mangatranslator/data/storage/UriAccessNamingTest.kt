package com.yuu18id.mangatranslator.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the readable name derived from a cache import. The Android
 * copy/persist calls cannot run on the JVM, but the naming contract is what
 * keeps album names and natural page ordering working.
 */
class UriAccessNamingTest {

    private fun cacheNameFor(displayName: String, uri: String): String {
        // Mirrors the sanitize + hash suffix logic in UriAccess.buildCacheName.
        val safeName = displayName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeIf { it.isNotBlank() && it != "." && it != ".." && it.contains('.') }
            ?: "page.png"
        val hash = uri.hashCode().toUInt().toString(16)
        val dot = safeName.lastIndexOf('.')
        return if (dot > 0) {
            "${safeName.substring(0, dot)}_$hash${safeName.substring(dot).lowercase()}"
        } else {
            "${safeName}_$hash"
        }
    }

    private val stripHashSuffix = Regex("_[0-9a-f]{8}(?=\\.[A-Za-z0-9]+$)")

    @Test
    fun cacheName_preservesExtensionAndOriginalBase() {
        val name = cacheNameFor("33.webp", "content://media/picker/1")
        assertTrue(name.startsWith("33_"))
        assertTrue(name.endsWith(".webp"))
    }

    @Test
    fun cacheName_stripsUnsafeCharacters() {
        val name = cacheNameFor("Tea Ceremony: 33.webp", "content://media/picker/1")
        assertTrue(name.endsWith(".webp"))
        assertTrue(name.matches(Regex("[A-Za-z0-9._-]+")))
    }

    @Test
    fun cacheName_differsPerUri() {
        assertNotEquals(
            cacheNameFor("33.webp", "content://media/picker/1"),
            cacheNameFor("33.webp", "content://media/picker/2")
        )
    }

    @Test
    fun fileNameRecoveredFromCacheName_matchesOriginal() {
        val cacheName = cacheNameFor("33.webp", "content://media/picker/1")
        assertEquals("33.webp", cacheName.replace(stripHashSuffix, ""))
    }

    @Test
    fun displayNameWithoutExtension_stillGetsAValidImageExtension() {
        val cacheName = cacheNameFor("page", "content://media/picker/3")
        assertTrue(cacheName.startsWith("page_"))
        assertTrue(cacheName.endsWith(".png"))
    }
}
