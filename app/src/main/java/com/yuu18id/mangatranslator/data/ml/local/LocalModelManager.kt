package com.yuu18id.mangatranslator.data.ml.local

import android.content.Context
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
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads GGUF models from Hugging Face into app-private storage and tracks
 * their progress. Models are never bundled in the APK.
 */
@Singleton
class LocalModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope
) {
    companion object {
        private const val TAG = "MangaTranslator"
        private const val USER_AGENT = "MangaTranslatorAndroid/1.1.6"
        private const val MIN_FREE_SPACE = 128L * 1024L * 1024L
    }

    private val modelDir: File = File(context.filesDir, "local_models").apply { mkdirs() }

    /**
     * Dedicated client for multi-gigabyte downloads: no overall call timeout,
     * no read timeout, and no body logging (which would buffer the GGUF).
     */
    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _states = MutableStateFlow<Map<String, LocalModelState>>(emptyMap())
    val states: StateFlow<Map<String, LocalModelState>> = _states.asStateFlow()

    private val activeDownloads = mutableSetOf<String>()
    private val activeLock = Mutex()

    init {
        refresh()
    }

    fun fileFor(model: LocalModelInfo): File = File(modelDir, model.fileName)

    fun isDownloaded(model: LocalModelInfo): Boolean {
        val file = fileFor(model)
        return file.isFile && file.length() == model.sizeBytes
    }

    fun refresh() {
        _states.value = LocalModelCatalog.models.associate { model ->
            model.id to if (isDownloaded(model)) {
                LocalModelState.Downloaded(fileFor(model).length())
            } else {
                LocalModelState.NotDownloaded
            }
        }
    }

    fun startDownload(modelId: String) {
        val model = LocalModelCatalog.findOrNull(modelId) ?: return
        applicationScope.launch {
            val started = activeLock.withLock {
                if (modelId in activeDownloads) {
                    false
                } else {
                    activeDownloads.add(modelId)
                    true
                }
            }
            if (!started) return@launch

            try {
                downloadInternal(model)
            } finally {
                activeLock.withLock { activeDownloads.remove(modelId) }
            }
        }
    }

    fun delete(modelId: String) {
        val model = LocalModelCatalog.findOrNull(modelId) ?: return
        applicationScope.launch(Dispatchers.IO) {
            fileFor(model).delete()
            partFile(model).delete()
            setState(modelId, LocalModelState.NotDownloaded)
        }
    }

    private suspend fun downloadInternal(model: LocalModelInfo) = withContext(Dispatchers.IO) {
        val target = fileFor(model)
        val part = partFile(model)

        if (isDownloaded(model)) {
            setState(model.id, LocalModelState.Downloaded(target.length()))
            return@withContext
        }

        try {
            val stat = StatFs(modelDir.absolutePath)
            val free = stat.availableBytes
            if (free < model.sizeBytes + MIN_FREE_SPACE) {
                throw IOException(
                    "Storage tidak cukup. Butuh sekitar ${formatBytes(model.sizeBytes + MIN_FREE_SPACE)}, tersedia ${formatBytes(free)}."
                )
            }

            setState(model.id, LocalModelState.Downloading(0L, model.sizeBytes))
            Log.i(TAG, "Downloading local model ${model.id} from ${model.downloadUrl}")

            val request = Request.Builder()
                .url(model.downloadUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} saat mengunduh ${model.displayName}")
                }
                val body = response.body ?: throw IOException("Respons unduhan kosong")
                val total = body.contentLength().takeIf { it > 0L } ?: model.sizeBytes

                part.delete()
                var downloaded = 0L
                var lastReported = 0L

                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReported >= 1_000_000L) {
                                lastReported = downloaded
                                setState(
                                    model.id,
                                    LocalModelState.Downloading(downloaded, total)
                                )
                            }
                        }
                    }
                }
            }

            val actual = part.length()
            if (actual != model.sizeBytes) {
                throw IOException(
                    "Ukuran model tidak sesuai: ${formatBytes(actual)} dari ${formatBytes(model.sizeBytes)}"
                )
            }

            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                throw IOException("Gagal menyimpan model ke ${target.absolutePath}")
            }

            setState(model.id, LocalModelState.Downloaded(actual))
            Log.i(TAG, "Local model ${model.id} ready (${formatBytes(actual)})")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            part.delete()
            Log.e(TAG, "Local model download failed: ${e.message}", e)
            setState(
                model.id,
                LocalModelState.Failed(e.message ?: "Unduhan gagal")
            )
        }
    }

    private fun partFile(model: LocalModelInfo): File =
        File(modelDir, "${model.fileName}.part")

    private fun setState(modelId: String, state: LocalModelState) {
        _states.update { current -> current + (modelId to state) }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> String.format(
            java.util.Locale.US,
            "%.1f GB",
            bytes / (1024.0 * 1024.0 * 1024.0)
        )
        bytes >= 1024L * 1024L -> String.format(
            java.util.Locale.US,
            "%.0f MB",
            bytes / (1024.0 * 1024.0)
        )
        else -> "${bytes / 1024L} KB"
    }
}
