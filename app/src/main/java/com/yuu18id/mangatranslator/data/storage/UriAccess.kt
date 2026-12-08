package com.yuu18id.mangatranslator.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

/**
 * Resolves a picker URI into something the app can still read later.
 *
 * Picker results (DocumentsUI, photo picker, share intents) only grant a
 * temporary read permission that dies with the activity that started the
 * dialog. Persisted grants are not always available either:
 * - ACTION_GET_CONTENT and the photo picker never offer persistable access,
 * - `file://` URIs cannot be opened through the ContentResolver at all,
 * - some providers (e.g. cloud/Downloads bridges) do not keep the grant.
 *
 * After a process death or when the Translate screen is recreated from its
 * navigation argument, those URIs then fail with
 * `Permission Denial: reading ... requires that you obtain access using
 * ACTION_OPEN_DOCUMENT`. To make picked pages durable, copy them into the
 * app's private cache and hand the file URI to the rest of the pipeline.
 */
object UriAccess {

    private const val TAG = "MangaTranslator"
    private const val IMPORT_DIR = "imported"

    /** Maximum decoded long side used for single-page translation. */
    const val MAX_IMAGE_DIM = 2048

    /** Refuse absurd imports instead of filling the heap with a broken file. */
    private const val MAX_IMPORT_BYTES = 96L * 1024 * 1024

    /**
     * Tries to keep the original URI usable first (persistable grant or plain
     * file). When that is not possible the content is copied to the cache and
     * the local file URI is returned.
     */
    fun resolve(context: Context, uri: Uri): Uri {
        if (uri.scheme == "file") return uri

        if (uri.scheme == "content") {
            if (tryPersistGrant(context, uri)) return uri
            copyToCache(context, uri)?.let { return Uri.fromFile(it) }
            // Copy failed (e.g. provider still holds one-shot access): return the
            // original URI and let the decode step report the real error.
            return uri
        }

        return uri
    }

    /**
     * Resolves a single-page pick as a compressed JPEG file.
     *
     * The returned URI must stay readable for the whole translation session, so
     * the page is always imported into app-private cache:
     * - the picker grant can die with the activity, and the navigation route is
     *   restored from the saved back stack after the user returns to the app,
     * - a full-size WebP can decode to 256 MB+ while the pipeline only uses
     *   2048px, so the copy is downscaled to that long side.
     */
    fun resolveAsImageFile(context: Context, uri: Uri): Uri {
        if (uri.scheme == "file") return uri
        if (uri.scheme != "content") return uri

        // Take the grant while the picker result is still alive.
        tryPersistGrant(context, uri)

        copyToCache(context, uri, downscale = true)?.let { return Uri.fromFile(it) }
        // The downscaled re-encode can fail for exotic formats; keep the raw
        // bytes rather than handing back a URI that may lose its grant.
        copyToCache(context, uri)?.let { return Uri.fromFile(it) }
        Log.w(TAG, "Falling back to the original picker URI for $uri")
        return uri
    }

    /**
     * For pages that are consumed in the current session (batch import), keep
     * the original URI when it is readable right now. This avoids copying an
     * entire chapter folder into the cache; durable single-page picks should
     * use [resolveAsImageFile] instead.
     */
    fun ensureReadable(context: Context, uri: Uri): Uri {
        if (uri.scheme == "file") return uri
        if (uri.scheme != "content") return uri

        tryPersistGrant(context, uri)
        val readable = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.read() }
            true
        }.getOrDefault(false)
        if (readable) return uri

        return copyToCache(context, uri)?.let { Uri.fromFile(it) } ?: uri
    }

    /** True when the URI can be opened for reading right now. */
    fun isReadable(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file") return File(uri.path ?: return false).canRead()
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.read() }
            true
        }.getOrDefault(false)
    }

    private fun tryPersistGrant(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrElse {
            Log.d(TAG, "No persistable permission for $uri: ${it.message}")
            false
        }
    }

    private fun copyToCache(context: Context, uri: Uri, downscale: Boolean = false): File? {
        val dir = File(context.cacheDir, IMPORT_DIR).apply { if (!exists()) mkdirs() }
        val target = File(dir, buildCacheName(context, uri))

        // Reuse an earlier copy so re-navigating to the same page does not
        // duplicate multi-megabyte images on every visit.
        if (target.exists() && target.length() > 0) return target

        val tmp = File(dir, "${target.name}.tmp")
        return try {
            if (downscale) {
                copyDownscaled(context, uri, tmp)
            } else {
                val bytes = readBytes(context, uri) ?: return null
                tmp.outputStream().use { output -> output.write(bytes) }
            }

            if (tmp.length() <= 0L) {
                tmp.delete()
                return null
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return null
            }
            Log.i(TAG, "Imported picked page $uri -> ${target.absolutePath}")
            target
        } catch (t: Throwable) {
            tmp.delete()
            Log.w(TAG, "Could not import picked page $uri: ${t.message}", t)
            null
        }
    }

    /**
     * Reads the picked image once, then decodes from memory.
     *
     * Decoding straight from the provider stream is fragile: some providers
     * hand out non-seekable pipes, `BitmapFactory` then fails on WebP headers,
     * and a partly consumed stream cannot be re-read. Reading the bytes first
     * avoids all of that and keeps the provider call short.
     */
    private fun copyDownscaled(context: Context, uri: Uri, target: File) {
        val bytes = readBytes(context, uri)
            ?: throw IllegalStateException("Provider returned no input stream")

        val bitmap = decodeDownscaled(bytes, MAX_IMAGE_DIM)
        try {
            target.outputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                    throw IllegalStateException("Could not encode imported page")
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeDownscaled(bytes: ByteArray, maxDim: Int): Bitmap {
        return try {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                if (info.size.width > maxDim || info.size.height > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(info.size.width, info.size.height)
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } catch (t: Throwable) {
            Log.d(TAG, "ImageDecoder import failed, retrying BitmapFactory: ${t.message}")
            decodeDownscaledWithBitmapFactory(bytes, maxDim)
        }
    }

    private fun decodeDownscaledWithBitmapFactory(bytes: ByteArray, maxDim: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("Unsupported image header")
        }

        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= maxDim) sample *= 2

        val decoded = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: throw IllegalStateException("Could not decode image")

        if (decoded.width <= maxDim && decoded.height <= maxDim) return decoded

        val scale = maxDim.toFloat() / maxOf(decoded.width, decoded.height)
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun readBytes(context: Context, uri: Uri): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_IMPORT_BYTES) {
                    throw IllegalStateException(
                        "Image is larger than ${MAX_IMPORT_BYTES / (1024 * 1024)} MB"
                    )
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    // The cache key must include a prefix, otherwise a JPEG copy named
    // "33.webp" would be treated as a WebP by the decoder.
    private fun buildCacheName(context: Context, uri: Uri): String {
        val plainName = when {
            uri.scheme == "file" -> uri.lastPathSegment
            else -> queryDisplayName(context, uri)
        }?.let { File(it).name }?.takeIf { it.isNotBlank() }

        // Sanitize so zip/dot tricks cannot escape the cache directory.
        val safeName = (plainName ?: "page.png")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeIf { it.isNotBlank() && it != "." && it != ".." && it.contains('.') }
            ?: "page.png"

        // Cache imports are always encoded as JPEG regardless of the source
        // extension, so always advertise .jpg and keep only the base name.
        val baseName = safeName.substringBeforeLast('.').trim('_').ifBlank { "page" }
        val hash = uri.toString().hashCode().toUInt().toString(16)
        return "import_${baseName}_$hash.jpg"
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        }.getOrNull()
    }
}
