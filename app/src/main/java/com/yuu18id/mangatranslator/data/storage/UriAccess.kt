package com.yuu18id.mangatranslator.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.io.File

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
    private const val IMPORT_SIDE_SAMPLE_DIM = MAX_IMAGE_DIM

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
     * A WebP page can decode to 256 MB+ at its full size while the pipeline
     * only uses 2048px, so the copy is downscaled to that long side instead of
     * being stored (or decoded) at full resolution.
     */
    fun resolveAsImageFile(context: Context, uri: Uri): Uri {
        if (uri.scheme == "file") return uri
        if (uri.scheme != "content") return uri

        // Grant the picker permission while the picker result is still alive.
        // The single-page screen receives this URI through a navigation route;
        // that route is restored from the saved back stack, and the transient
        // grant is gone by then. Persisting the grant is not enough on every
        // provider, so always import a local copy.
        tryPersistGrant(context, uri)
        copyToCache(context, uri, downscale = true)?.let { return Uri.fromFile(it) }
        // The downscaled re-encode can fail for exotic formats; keep the raw
        // bytes rather than handing back a URI that may lose its grant.
        copyToCache(context, uri)?.let { return Uri.fromFile(it) }
        return resolve(context, uri)
    }

    /**
     * For pages that are consumed in the current session (batch import), keep
     * the original URI when it is readable right now. This avoids copying an
     * entire chapter folder into the cache; durable single-page picks should
     * use [resolve] instead.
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
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                } ?: return null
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
            Log.w(TAG, "Could not import picked page $uri: ${t.message}")
            null
        }
    }

    private fun copyDownscaled(context: Context, uri: Uri, target: File) {
        val options = android.graphics.BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, options)
        } ?: throw IllegalStateException("Provider returned no input stream")
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw IllegalStateException("Unsupported image header")
        }

        var sample = 1
        val longest = maxOf(options.outWidth, options.outHeight)
        while (longest / (sample * 2) >= IMPORT_SIDE_SAMPLE_DIM) {
            sample *= 2
        }

        val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            android.graphics.BitmapFactory.decodeStream(
                input,
                null,
                android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
            )
        } ?: throw IllegalStateException("Could not decode image")

        val scale = MAX_IMAGE_DIM.toFloat() / maxOf(bitmap.width, bitmap.height)
        val scaled = if (scale < 1f) {
            android.graphics.Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== bitmap) bitmap.recycle() }
        } else {
            bitmap
        }

        target.outputStream().use { output ->
            if (!scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, output)) {
                throw IllegalStateException("Could not encode imported page")
            }
        }
        scaled.recycle()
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
