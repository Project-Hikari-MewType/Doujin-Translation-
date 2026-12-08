package com.yuu18id.mangatranslator.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer

object BitmapDecoder {

    private const val TAG = "MangaTranslator"

    /**
     * Decodes a Bitmap from the given URI with downsampling to fit within [maxDim] dimensions.
     *
     * `file://` URIs are opened directly instead of through the ContentResolver:
     * some OEM builds reject `ImageDecoder.createSource(ContentResolver, fileUri)`
     * with "No content provider", which used to surface as a load failure for
     * every image imported into app cache.
     */
    fun decodeFromUri(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap {
        if (uri.scheme == "file") return decodeFile(uri, maxDim)

        return try {
            decodeSource(
                ImageDecoder.createSource(context.contentResolver, uri),
                maxDim
            )
        } catch (t: Throwable) {
            // A SecurityException means the grant is gone; the caller must
            // import the page instead of silently retrying.
            if (t is SecurityException) throw t
            Log.d(TAG, "ImageDecoder failed for $uri, decoding its bytes: ${t.message}")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw t
            decodeBytes(bytes, maxDim)
        }
    }

    private fun decodeFile(uri: Uri, maxDim: Int): Bitmap {
        val path = requireNotNull(uri.path) { "file URI without path: $uri" }
        return try {
            decodeSource(ImageDecoder.createSource(File(path)), maxDim)
        } catch (t: Throwable) {
            if (t is SecurityException) throw t
            Log.d(TAG, "ImageDecoder failed for file $path, decoding its bytes: ${t.message}")
            decodeBytes(FileInputStream(File(path)).use { it.readBytes() }, maxDim)
        }
    }

    private fun decodeSource(source: ImageDecoder.Source, maxDim: Int): Bitmap {
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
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
    }

    private fun decodeBytes(bytes: ByteArray, maxDim: Int): Bitmap {
        return try {
            decodeSource(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), maxDim)
        } catch (t: Throwable) {
            if (t is SecurityException) throw t
            Log.d(TAG, "ImageDecoder failed for bytes, falling back to BitmapFactory: ${t.message}")
            decodeBytesWithBitmapFactory(bytes, maxDim)
        }
    }

    private fun decodeBytesWithBitmapFactory(bytes: ByteArray, maxDim: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Unsupported or corrupt image")
        }

        var inSampleSize = 1
        if (bounds.outHeight > maxDim || bounds.outWidth > maxDim) {
            val halfHeight = bounds.outHeight / 2
            val halfWidth = bounds.outWidth / 2
            while ((halfHeight / inSampleSize) >= maxDim || (halfWidth / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }

        val decoded = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inMutable = true
            }
        ) ?: throw IOException("Failed to decode image bytes")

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

    /** Kept for callers that only have a stream (e.g. tests). */
    fun decodeFromStream(stream: InputStream, maxDim: Int = 2048): Bitmap {
        return decodeBytes(stream.use { it.readBytes() }, maxDim)
    }
}
