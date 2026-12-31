package com.yuu18id.mangatranslator.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.yuu18id.mangatranslator.MainActivity
import com.yuu18id.mangatranslator.R
import com.yuu18id.mangatranslator.data.ml.local.LocalModelCatalog
import com.yuu18id.mangatranslator.data.ml.local.LocalModelManager
import com.yuu18id.mangatranslator.data.ml.local.LocalModelState
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModel
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModelManager
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModelState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps local AI (GGUF) and OCR model downloads alive while the app is in the
 * background, mirroring [BatchTranslationService]'s foreground/wake-lock
 * approach. Progress is rendered from the managers' StateFlows so the
 * notification always reflects the real download state.
 */
@AndroidEntryPoint
class ModelDownloadService : Service() {

    @Inject
    lateinit var localModelManager: LocalModelManager

    @Inject
    lateinit var ocrModelManager: ChimahonOcrModelManager

    companion object {
        const val CHANNEL_ID = "model_download_channel"
        const val NOTIFICATION_ID = 5001
        const val COMPLETE_NOTIFICATION_ID = 5002

        const val ACTION_START = "com.yuu18id.mangatranslator.action.START_MODEL_DOWNLOAD_SERVICE"
        const val ACTION_STOP = "com.yuu18id.mangatranslator.action.STOP_MODEL_DOWNLOAD_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Throwable) {
                android.util.Log.e(TAG, "Could not start foreground model download service: ${e.message}", e)
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, ModelDownloadService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            } catch (_: Throwable) {
                // Fall back to cancelling the ongoing notification if the service
                // cannot be reached from the background.
                try {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.cancel(NOTIFICATION_ID)
                } catch (_: Throwable) {}
            }
        }

        private const val TAG = "ModelDownloadService"

        data class Progress(
            val active: Boolean = false,
            val title: String = "",
            val percent: Int = -1,
            val multipleCount: Int = 0,
            val completedCount: Int = 0,
            val failedMessage: String? = null
        )

        private fun hasActiveDownload(
            models: Map<String, LocalModelState>,
            ocr: Map<ChimahonOcrModel, ChimahonOcrModelState>
        ): Boolean {
            return models.values.any { it is LocalModelState.Downloading } ||
                ocr.values.any { it is ChimahonOcrModelState.Downloading }
        }

        fun buildOngoingNotification(context: Context, progress: Progress): Notification {
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.notification_model_download_title))
                .setOngoing(true)
                .setContentIntent(contentIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)

            val text = when {
                progress.multipleCount > 1 ->
                    context.getString(
                        R.string.notification_model_download_multiple,
                        progress.multipleCount,
                        progress.percent.coerceAtLeast(0)
                    )
                progress.title.isNotBlank() && progress.percent >= 0 ->
                    context.getString(
                        R.string.notification_model_download_progress,
                        progress.title,
                        progress.percent
                    )
                progress.title.isNotBlank() ->
                    context.getString(R.string.notification_model_download_preparing)
                else ->
                    context.getString(R.string.notification_model_download_preparing)
            }
            builder.setContentText(text)
            if (progress.percent >= 0) {
                builder.setProgress(100, progress.percent, progress.percent == 0)
            } else {
                builder.setProgress(0, 0, true)
            }
            return builder.build()
        }

        fun buildCompleteNotification(context: Context): Notification {
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.notification_model_download_complete_title))
                .setContentText(context.getString(R.string.notification_model_download_complete_msg))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        }

        fun buildFailedNotification(context: Context, message: String): Notification {
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.notification_model_download_failed_title))
                .setContentText(context.getString(R.string.notification_model_download_failed_msg, message))
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var notificationManager: NotificationManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var isForegroundActive = false
    private var lastHadActive = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        acquireWakeLock()

        serviceScope.launch {
            localModelManager.states.collect { updateNotification() }
        }
        serviceScope.launch {
            ocrModelManager.states.collect { updateNotification() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val notification = buildOngoingNotification(this, Progress())
                startForegroundCompat(notification)
                updateNotification()
            }
            ACTION_STOP -> handleStop()
        }
        return START_NOT_STICKY
    }

    private fun updateNotification() {
        if (!isForegroundActive) return
        val models = localModelManager.states.value
        val ocr = ocrModelManager.states.value

        val downloadingModels = models.entries.filter { it.value is LocalModelState.Downloading }
        val downloadingOcr = ocr.entries.filter { it.value is ChimahonOcrModelState.Downloading }
        val activeCount = downloadingModels.size + downloadingOcr.size

        if (activeCount == 0) {
            if (lastHadActive) {
                val hadFailure = models.values.any { it is LocalModelState.Failed } ||
                    ocr.values.any { it is ChimahonOcrModelState.Failed }
                val hadDownloaded = models.values.any { it is LocalModelState.Downloaded } ||
                    ocr.values.any { it is ChimahonOcrModelState.Downloaded }
                handleStop(showComplete = !hadFailure && hadDownloaded, failedMessage = firstFailure(models, ocr))
            }
            return
        }
        lastHadActive = true

        val progress = when {
            activeCount > 1 -> {
                val total = (downloadingModels.sumOf { (id, state) ->
                    (state as LocalModelState.Downloading).totalBytes
                } + downloadingOcr.sumOf { (_, state) ->
                    (state as ChimahonOcrModelState.Downloading).totalBytes
                }).coerceAtLeast(1L)
                val downloaded = downloadingModels.sumOf { (_, state) ->
                    (state as LocalModelState.Downloading).downloadedBytes
                } + downloadingOcr.sumOf { (_, state) ->
                    (state as ChimahonOcrModelState.Downloading).downloadedBytes
                }
                Progress(
                    active = true,
                    percent = ((downloaded.toDouble() / total.toDouble()) * 100).toInt().coerceIn(0, 100),
                    multipleCount = activeCount
                )
            }
            downloadingModels.isNotEmpty() -> {
                val (id, state) = downloadingModels.first()
                val downloading = state as LocalModelState.Downloading
                Progress(
                    active = true,
                    title = LocalModelCatalog.findOrNull(id)?.displayName ?: id,
                    percent = (downloading.progress * 100).toInt().coerceIn(0, 100)
                )
            }
            else -> {
                val (model, state) = downloadingOcr.first()
                val downloading = state as ChimahonOcrModelState.Downloading
                Progress(
                    active = true,
                    title = model.displayName,
                    percent = (downloading.progress * 100).toInt().coerceIn(0, 100)
                )
            }
        }
        notificationManager.notify(NOTIFICATION_ID, buildOngoingNotification(this, progress))
    }

    private fun firstFailure(
        models: Map<String, LocalModelState>,
        ocr: Map<ChimahonOcrModel, ChimahonOcrModelState>
    ): String? {
        models.values.firstNotNullOfOrNull { (it as? LocalModelState.Failed)?.message }
            ?.let { return it }
        return ocr.values.firstNotNullOfOrNull { (it as? ChimahonOcrModelState.Failed)?.message }
    }

    private fun handleStop(showComplete: Boolean = false, failedMessage: String? = null) {
        if (!isForegroundActive) return
        isForegroundActive = false
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (failedMessage != null) {
            notificationManager.notify(COMPLETE_NOTIFICATION_ID, buildFailedNotification(this, failedMessage))
        } else if (showComplete) {
            notificationManager.notify(COMPLETE_NOTIFICATION_ID, buildCompleteNotification(this))
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        isForegroundActive = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "MangaTranslator:ModelDownloadWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(2 * 60 * 60 * 1000L) // 2 hours safety timeout for large models
            }
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_model_download_title),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_model_download_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }
}
