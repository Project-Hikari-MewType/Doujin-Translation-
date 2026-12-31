package com.yuu18id.mangatranslator.data.ml.ocr.chimahon

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

/** Decodes image bytes into a software ARGB_8888 bitmap for the local OCR engines. */
object OcrBitmapDecoder {
    fun decode(data: ByteArray, sampleSize: Int = 1): Bitmap {
        require(data.isNotEmpty()) { "Image data is empty" }
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = sampleSize.coerceAtLeast(1)
        }
        val decoded = BitmapFactory.decodeByteArray(data, 0, data.size, options)
            ?: throw IOException("Failed to decode image for OCR")
        if (decoded.config == Bitmap.Config.ARGB_8888) return decoded
        val copy = decoded.copy(Bitmap.Config.ARGB_8888, false) ?: return decoded
        decoded.recycle()
        return copy
    }
}
