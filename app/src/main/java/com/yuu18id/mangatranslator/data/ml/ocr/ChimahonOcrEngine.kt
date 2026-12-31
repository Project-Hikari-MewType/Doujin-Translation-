package com.yuu18id.mangatranslator.data.ml.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import com.yuu18id.mangatranslator.data.ml.OcrEngine
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModel
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModelManager
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.EngineLine
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.OcrLanguage
import com.yuu18id.mangatranslator.domain.model.Language
import com.yuu18id.mangatranslator.domain.model.OcrConfig
import com.yuu18id.mangatranslator.domain.model.OcrType
import com.yuu18id.mangatranslator.domain.model.Quadrilateral
import com.yuu18id.mangatranslator.domain.model.TextBlock
import chimahon.local.ocr.LensEngine
import chimahon.local.ocr.PaddleOcrEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adapter exposing Chimahon's local Paddle OCR / Lens (ScreenAI) engines
 * through this app's [OcrEngine] contract. Provenance: adapted from
 * https://github.com/Chimahon/chimahon (`chimahon-local-ocr`, GPLv3).
 */
@Singleton
class ChimahonOcrEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelManager: ChimahonOcrModelManager,
    private val colorExtractor: ColorExtractor
) : OcrEngine {

    companion object {
        private const val TAG = "MangaTranslator"

        fun mapLanguage(lang: Language?): OcrLanguage = when (lang) {
            Language.JPN -> OcrLanguage.JAPANESE
            Language.CHS, Language.CHT -> OcrLanguage.CHINESE
            Language.KOR -> OcrLanguage.KOREAN
            Language.ENG -> OcrLanguage.ENGLISH
            Language.ARA -> OcrLanguage.ARABIC
            Language.THA -> OcrLanguage.THAI
            Language.RUS, Language.UKR -> OcrLanguage.RUSSIAN
            Language.VIE -> OcrLanguage.VIETNAMESE
            Language.FRA -> OcrLanguage.FRENCH
            Language.DEU -> OcrLanguage.GERMAN
            Language.ESP -> OcrLanguage.SPANISH
            Language.POR -> OcrLanguage.PORTUGUESE
            else -> OcrLanguage.JAPANESE
        }
    }

    private var paddleEngine: PaddleOcrEngine? = null
    private var lensEngine: LensEngine? = null

    private fun engineFor(type: OcrType): com.yuu18id.mangatranslator.data.ml.ocr.chimahon.OcrEngine {
        return when (type) {
            OcrType.PADDLE_OCR -> {
                if (!modelManager.isDownloaded(ChimahonOcrModel.PADDLE)) {
                    throw IllegalStateException(
                        "Model Paddle OCR belum diunduh. Buka Pengaturan > Model OCR Lokal lalu unduh Paddle OCR."
                    )
                }
                paddleEngine ?: PaddleOcrEngine(context).also { paddleEngine = it }
            }
            OcrType.SCREENAI_OCR -> {
                if (!modelManager.isDownloaded(ChimahonOcrModel.SCREENAI)) {
                    throw IllegalStateException(
                        "Model Google Lens/ScreenAI belum diunduh. Buka Pengaturan > Model OCR Lokal lalu unduh ScreenAI."
                    )
                }
                lensEngine ?: LensEngine(context).also { lensEngine = it }
            }
            else -> throw IllegalArgumentException("Bukan engine OCR lokal Chimahon: $type")
        }
    }

    private fun encodePng(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private fun EngineLine.toQuadrilateral(image: Bitmap): Quadrilateral {
        val l = (bbox.left * image.width).toFloat().coerceIn(0f, image.width.toFloat())
        val t = (bbox.top * image.height).toFloat().coerceIn(0f, image.height.toFloat())
        val r = (bbox.right * image.width).toFloat().coerceIn(0f, image.width.toFloat())
        val b = (bbox.bottom * image.height).toFloat().coerceIn(0f, image.height.toFloat())
        val pts = listOf(PointF(l, t), PointF(r, t), PointF(r, b), PointF(l, b))
        val quad = Quadrilateral.fromPoints(pts, text = text, prob = 1f)
        val colors = try {
            val x = l.toInt().coerceIn(0, (image.width - 1).coerceAtLeast(0))
            val y = t.toInt().coerceIn(0, (image.height - 1).coerceAtLeast(0))
            val w = (r.toInt() - x).coerceIn(1, image.width - x)
            val h = (b.toInt() - y).coerceIn(1, image.height - y)
            val crop = Bitmap.createBitmap(image, x, y, w, h)
            try { colorExtractor.extractColorsFromBitmap(crop) } finally { crop.recycle() }
        } catch (_: Throwable) {
            null
        }
        return quad.copy(
            fgColor = colors?.fg ?: intArrayOf(0, 0, 0),
            bgColor = colors?.bg ?: intArrayOf(255, 255, 255)
        )
    }

    private suspend fun recognizeLines(
        image: Bitmap,
        type: OcrType,
        language: Language?
    ): List<Quadrilateral> = withContext(Dispatchers.Default) {
        val engine = engineFor(type)
        try {
            when (engine) {
                is PaddleOcrEngine -> {
                    if (!engine.init()) {
                        throw IllegalStateException(
                            "Gagal menginisialisasi Paddle OCR (libpaddle_ocr.so atau file model tidak dapat dimuat). Unduh ulang model Paddle OCR di Pengaturan."
                        )
                    }
                }
                is LensEngine -> {
                    engine.init()
                    if (!engine.isInitialized()) {
                        throw IllegalStateException(
                            "Gagal menginisialisasi Google Lens/ScreenAI (native library atau aset lens tidak dapat dimuat). Perangkat harus arm64-v8a."
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            if (t is IllegalStateException) throw t
            val cause = generateSequence(t) { it.cause }.lastOrNull()
            throw IllegalStateException(
                "Gagal menginisialisasi ${type.displayName}: ${cause?.message ?: t.message ?: "error tidak diketahui"}",
                t
            )
        }
        val bytes = encodePng(image)
        try {
            val lines: List<EngineLine> = engine.recognize(bytes, mapLanguage(language))
            lines.map { it.toQuadrilateral(image) }
        } catch (e: IllegalStateException) {
            throw e
        } catch (t: Throwable) {
            val cause = generateSequence(t) { it.cause }.lastOrNull()
            Log.e(TAG, "Chimahon OCR engine ${type.name} failed", t)
            throw IllegalStateException(
                "Mesin ${type.displayName} gagal memproses gambar: ${cause?.message ?: t.message ?: "error tidak diketahui"}",
                t
            )
        }
    }

    override suspend fun recognize(
        image: Bitmap,
        textRegions: List<Quadrilateral>,
        config: OcrConfig
    ): List<Quadrilateral> {
        if (!config.ocrType.isExternalLocalEngine) return emptyList()
        return recognizeLines(image, config.ocrType, config.sourceLanguage)
    }

    override suspend fun recognizeBlocks(
        image: Bitmap,
        blocks: List<TextBlock>,
        config: OcrConfig
    ): List<TextBlock> {
        if (!config.ocrType.isExternalLocalEngine) return emptyList()
        // Local engines run full-page detection themselves; map by reading order.
        val quads = recognize(image, emptyList(), config)
        if (quads.isEmpty()) return blocks
        return blocks.mapIndexedNotNull { index, block ->
            val q = quads.getOrNull(index) ?: return@mapIndexedNotNull block
            block.copy(lines = listOf(q), text = q.text)
        }
    }

    fun isAvailable(type: OcrType): Boolean = when (type) {
        OcrType.PADDLE_OCR -> modelManager.isDownloaded(ChimahonOcrModel.PADDLE)
        OcrType.SCREENAI_OCR -> modelManager.isDownloaded(ChimahonOcrModel.SCREENAI)
        else -> false
    }
}
