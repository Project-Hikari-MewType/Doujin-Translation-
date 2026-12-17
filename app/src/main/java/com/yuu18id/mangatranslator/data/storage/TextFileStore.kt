package com.yuu18id.mangatranslator.data.storage

import android.content.Context
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Reads and writes subtitle files as plain text.
 *
 * Kept beside [UriAccess] so the same "keep the grant, otherwise import"
 * rules apply to text picks: a subtitle opened through the picker must still be
 * readable if the editor screen is restored later.
 */
object TextFileStore {

    private const val MAX_BYTES = 8L * 1024 * 1024

    /**
     * Encodings tried after UTF-8 fails.
     *
     * Resolved lazily: `Charset.forName` throws for encodings a specific
     * Android build does not ship, and a throwing static initializer would
     * surface as an opaque [ExceptionInInitializerError] on first use.
     */
    private val fallbackCharsets: List<Charset> by lazy {
        listOf("Shift_JIS", "GB18030", "windows-1252")
            .mapNotNull { name -> runCatching { Charset.forName(name) }.getOrNull() }
            .distinct()
    }

    fun displayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment?.let { File(it).name }
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
    }

    fun read(context: Context, uri: Uri): String {
        val readable = UriAccess.ensureReadable(context, uri)
        val stream = context.contentResolver.openInputStream(readable)
            ?: throw IllegalStateException("File tidak dapat dibaca")

        val bytes = stream.use { input ->
            val buffer = ByteArray(32 * 1024)
            val output = java.io.ByteArrayOutputStream()
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BYTES) {
                    throw IllegalStateException("File subtitle terlalu besar (maksimal 8 MB)")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }

        return decode(bytes)
    }

    fun write(context: Context, uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            output.write(text.toByteArray(StandardCharsets.UTF_8))
        } ?: throw IllegalStateException("File tidak dapat ditulis")
    }

    /**
     * Subtitle files in the wild are not always UTF-8. Try UTF-8 first (the
     * format this app always writes), then a few common East Asian encodings.
     */
    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""

        // UTF-16 with BOM.
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
                    .removePrefix("\uFEFF")
            }
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
                    .removePrefix("\uFEFF")
            }
        }

        strictDecode(bytes, StandardCharsets.UTF_8)?.let {
            return it.removePrefix("\uFEFF")
        }
        val fallback = fallbackCharsets
        for (charset in fallback) {
            strictDecode(bytes, charset)?.let { return it }
        }
        // Last resort: never fail to open a file the user picked.
        return String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
    }

    private fun strictDecode(bytes: ByteArray, charset: Charset): String? = runCatching {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    }.getOrNull()
}
