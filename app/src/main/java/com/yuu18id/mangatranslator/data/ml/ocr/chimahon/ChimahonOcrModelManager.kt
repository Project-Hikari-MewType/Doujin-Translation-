package com.yuu18id.mangatranslator.data.ml.ocr.chimahon

import android.content.Context
import android.os.Build
import android.os.StatFs
import android.util.Log
import com.yuu18id.mangatranslator.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local OCR bundles adapted from Chimahon's `chimahon-local-ocr`
 * (https://github.com/Chimahon/chimahon, GPLv3). Model weights are downloaded
 * from `Chimahon/chimahon-local-models` release v2.9 into app-private storage.
 * Native libraries are packaged in the APK jniLibs because Android 10+ cannot
 * dlopen() shared libraries from writable app storage.
 */
enum class ChimahonOcrModel(
    val dirName: String,
    val zipName: String,
    val displayName: String,
    val downloadSizeBytes: Long,
    val description: String
) {
    PADDLE(
        dirName = "paddle_ocr",
        zipName = "paddle-ocr.zip",
        displayName = "Paddle OCR (Chimahon)",
        downloadSizeBytes = 17_475_130L,
        description = "Manga-tuned PP-OCRv6 detection + recognition with furigana filtering. Small download, works fully offline after install."
    ),
    SCREENAI(
        dirName = "screenai_models",
        zipName = "models.zip",
        displayName = "Google Lens / ScreenAI On-Device (Chimahon)",
        downloadSizeBytes = 63_061_711L,
        description = "Google Lens on-device OCR engine (multi-script, strong Japanese vertical text). Requires the lens_asset_init native shim bundled in this APK."
    );

    companion object {
        const val DEFAULT_RELEASE_VERSION = "2.9"
        const val RELEASE_BASE_URL =
            "https://github.com/Chimahon/chimahon-local-models/releases/download/v"

    }

    fun downloadUrl(version: String = DEFAULT_RELEASE_VERSION): String =
        "$RELEASE_BASE_URL$version/$zipName"
}

sealed interface ChimahonOcrModelState {
    data object NotDownloaded : ChimahonOcrModelState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : ChimahonOcrModelState {
        val progress: Float
            get() = if (totalBytes > 0) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
    }
    data class Downloaded(val bytes: Long) : ChimahonOcrModelState
    data class Failed(val message: String) : ChimahonOcrModelState
}

@Singleton
class ChimahonOcrModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope
) {
    companion object {
        private const val TAG = "MangaTranslator"
        private const val MIN_FREE_SPACE = 64L * 1024L * 1024L
    }

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _states = MutableStateFlow<Map<ChimahonOcrModel, ChimahonOcrModelState>>(emptyMap())
    val states: StateFlow<Map<ChimahonOcrModel, ChimahonOcrModelState>> = _states.asStateFlow()

    private val activeDownloads = mutableSetOf<ChimahonOcrModel>()
    private val lock = Mutex()

    init {
        refresh()
    }

    fun bundleDir(model: ChimahonOcrModel): File = File(context.filesDir, model.dirName)

    fun supportedAbi(): String? = when {
        "arm64-v8a" in Build.SUPPORTED_ABIS -> "arm64-v8a"
        "armeabi-v7a" in Build.SUPPORTED_ABIS -> "armeabi-v7a"
        else -> null
    }

    fun requiredFiles(model: ChimahonOcrModel, abi: String? = supportedAbi()): List<File> {
        val resolvedAbi = abi ?: return emptyList()
        val root = bundleDir(model)
        return when (model) {
            ChimahonOcrModel.PADDLE -> listOf(
                File(root, "manga_det_fp16.param"),
                File(root, "manga_det_fp16.bin"),
                File(root, "manga_rec_fp16.param"),
                File(root, "manga_rec_fp16.bin"),
                File(root, "ppocrv6_dict.txt")
            )
            ChimahonOcrModel.SCREENAI -> listOf(
                File(root, "lots_multiscript_v8_runner.binarypb"),
                File(root, "lots_multiscript_v8_engine_patched.binarypb"),
                File(root, "third_party/lens/line_detector/v688492737/gocr_group_rpn_text_detection_config_2024_q4.binarypb"),
                File(root, "third_party/lens/line_recognition/v678672708/recognizer_jpan.tflite"),
                File(root, "third_party/lens/line_recognition/v678672708/recognizer_jpan_lm.compact_fst.gz")
            )
        }
    }

    fun isDownloaded(model: ChimahonOcrModel): Boolean {
        val abi = supportedAbi() ?: return false
        if (model == ChimahonOcrModel.SCREENAI && abi != "arm64-v8a") return false
        recover(model)
        return requiredFiles(model, abi).all { it.isFile && it.length() > 0L }
    }

    fun refresh() {
        _states.value = ChimahonOcrModel.entries.associateWith { model ->
            if (isDownloaded(model)) {
                ChimahonOcrModelState.Downloaded(bundleDir(model).walkTopDown().filter { it.isFile }.sumOf { it.length() })
            } else {
                ChimahonOcrModelState.NotDownloaded
            }
        }
    }

    fun startDownload(model: ChimahonOcrModel) {
        applicationScope.launch {
            val started = lock.withLock {
                if (model in activeDownloads) false else {
                    activeDownloads.add(model)
                    true
                }
            }
            if (!started) return@launch
            try {
                downloadInternal(model)
            } finally {
                lock.withLock { activeDownloads.remove(model) }
            }
        }
    }

    fun delete(model: ChimahonOcrModel) {
        applicationScope.launch(Dispatchers.IO) {
            val dir = bundleDir(model)
            val previous = File(context.filesDir, ".${model.dirName}.previous")
            if (dir.exists()) dir.deleteRecursively()
            if (previous.exists()) previous.deleteRecursively()
            setState(model, ChimahonOcrModelState.NotDownloaded)
        }
    }

    private suspend fun downloadInternal(model: ChimahonOcrModel) = withContext(Dispatchers.IO) {
        val abi = supportedAbi()
        if (abi == null) {
            setState(model, ChimahonOcrModelState.Failed("Arsitektur perangkat tidak didukung (butuh arm64-v8a atau armeabi-v7a)."))
            return@withContext
        }
        if (model == ChimahonOcrModel.SCREENAI && abi != "arm64-v8a") {
            setState(model, ChimahonOcrModelState.Failed("ScreenAI/Lens hanya didukung pada perangkat arm64-v8a (64-bit)."))
            return@withContext
        }
        val stat = StatFs(context.filesDir.absolutePath)
        if (stat.availableBytes < model.downloadSizeBytes * 3 + MIN_FREE_SPACE) {
            setState(
                model,
                ChimahonOcrModelState.Failed(
                    "Penyimpanan tidak cukup untuk mengunduh dan mengekstrak ${model.displayName}."
                )
            )
            return@withContext
        }

        val part = File(context.filesDir, ".${model.dirName}.zip.part")
        try {
            setState(model, ChimahonOcrModelState.Downloading(0L, model.downloadSizeBytes))
            val request = Request.Builder()
                .url(model.downloadUrl())
                .header("User-Agent", "MangaTranslatorAndroid/1.1.6")
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Gagal mengunduh ${model.displayName}: HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Respons unduhan kosong")
                val total = body.contentLength().takeIf { it > 0L } ?: model.downloadSizeBytes
                part.delete()
                var downloaded = 0L
                var lastReported = 0L
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReported >= 500_000L) {
                                lastReported = downloaded
                                setState(model, ChimahonOcrModelState.Downloading(downloaded, total))
                            }
                        }
                    }
                }
            }
            installZip(model, part, abi)
            part.delete()
            val size = bundleDir(model).walkTopDown().filter { it.isFile }.sumOf { it.length() }
            setState(model, ChimahonOcrModelState.Downloaded(size))
            Log.i(TAG, "Chimahon OCR model ${model.name} installed (${size} bytes)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            part.delete()
            Log.e(TAG, "Failed to install ${model.name}: ${e.message}", e)
            setState(model, ChimahonOcrModelState.Failed(e.message ?: "Unduhan gagal"))
        }
    }

    private fun installZip(model: ChimahonOcrModel, zipFile: File, abi: String) {
        val filesDir = context.filesDir
        val staging = File.createTempFile(".${model.dirName}-", ".staging", filesDir)
        check(staging.delete() && staging.mkdirs()) { "Gagal menyiapkan folder sementara" }
        val expectedRoot = model.dirName
        val candidate = File(staging, expectedRoot).canonicalFile
        try {
            zipFile.inputStream().use { stream ->
                ZipInputStream(stream).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name
                        check(name == "$expectedRoot/" || name.startsWith("$expectedRoot/")) {
                            "Arsip model berisi entri tidak dikenal: $name"
                        }
                        val file = File(staging, name).canonicalFile
                        check(file == candidate || file.path.startsWith(candidate.path + File.separator)) {
                            "Arsip model berisi path tidak aman: $name"
                        }
                        if (name.startsWith("$expectedRoot/lib/")) {
                            // Native libraries are bundled in the APK jniLibs;
                            // skip them here so they are not stored redundantly
                            // (and cannot be loaded from writable storage anyway).
                            zip.closeEntry()
                            continue
                        }
                        if (entry.isDirectory) {
                            file.mkdirs()
                        } else {
                            file.parentFile?.mkdirs()
                            FileOutputStream(file).use { zip.copyTo(it) }
                        }
                        zip.closeEntry()
                    }
                }
            }
            // Replace with the validated bundle, keeping a backup for rollback.
            val required = requiredFiles(model, abi).map { it.relativeTo(bundleDir(model)).path }
            require(required.all { rel -> File(candidate, rel).let { it.isFile && it.length() > 0L } }) {
                "Arsip model ${model.zipName} tidak lengkap untuk ABI $abi"
            }
            val target = bundleDir(model)
            val previous = File(filesDir, ".${model.dirName}.previous")
            if (previous.exists()) previous.deleteRecursively()
            if (target.exists() && !target.renameTo(previous)) {
                error("Gagal mencadangkan model lama")
            }
            if (!candidate.renameTo(target)) {
                if (previous.exists()) previous.renameTo(target)
                error("Gagal memasang model baru")
            }
            previous.deleteRecursively()
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun recover(model: ChimahonOcrModel) {
        val target = bundleDir(model)
        val previous = File(context.filesDir, ".${model.dirName}.previous")
        if (previous.exists() && !target.exists()) {
            previous.renameTo(target)
        } else if (previous.exists()) {
            previous.deleteRecursively()
        }
    }

    private fun setState(model: ChimahonOcrModel, state: ChimahonOcrModelState) {
        _states.update { it + (model to state) }
    }
}
