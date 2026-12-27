package com.anomah.downloader.engine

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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.anomah.downloader.MainActivity
import com.anomah.downloader.data.ActiveDownloadState
import com.anomah.downloader.data.DownloadFormat
import com.anomah.downloader.data.DownloadRecord
import com.anomah.downloader.data.MediaPublisher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class DownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                DownloadController.activeProcessId?.let { YtDlpEngine.cancelDownload(it) }
                downloadJob?.cancel()
                DownloadController.updateDownloadState(
                    ActiveDownloadState(isDownloading = false, statusLine = "Cancelled")
                )
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
                val formatId = intent.getStringExtra(EXTRA_FORMAT_ID) ?: DownloadFormat.P720.id
                val embedThumb = intent.getBooleanExtra(EXTRA_EMBED_THUMB, true)
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Downloading media..." }
                if (url.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundSafe(buildNotification(title, "Starting...", 0, true))
                runDownload(url, DownloadFormat.fromId(formatId), embedThumb, title)
            }
        }
        return START_NOT_STICKY
    }

    private fun runDownload(
        url: String,
        format: DownloadFormat,
        embedThumb: Boolean,
        displayTitle: String
    ) {
        downloadJob?.cancel()
        val processId = YtDlpEngine.newProcessId()
        DownloadController.activeProcessId = processId

        downloadJob = serviceScope.launch {
            var tempFile: File? = null
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            DownloadController.updateDownloadState(
                ActiveDownloadState(
                    isDownloading = true,
                    progress = 0f,
                    etaSeconds = -1L,
                    statusLine = "Preparing download...",
                    title = displayTitle,
                    formatBadge = format.shortBadge
                )
            )

            try {
                var lastNotifTime = 0L
                tempFile = YtDlpEngine.downloadMedia(
                    context = applicationContext,
                    url = url,
                    format = format,
                    embedThumbnail = embedThumb,
                    processId = processId
                ) { percent, eta, line ->
                    val cleanLine = line.trim().take(120)
                    DownloadController.mutateDownloadState { cur ->
                        cur.copy(
                            isDownloading = true,
                            progress = if (percent > 0f) percent else cur.progress,
                            etaSeconds = eta,
                            statusLine = cleanLine.ifEmpty { "Downloading..." }
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastNotifTime >= 500L) {
                        lastNotifTime = now
                        val pInt = percent.toInt()
                        val sub = if (pInt > 0) "$pInt% • ${format.shortBadge}" else cleanLine.ifEmpty { "Working..." }
                        manager.notify(
                            NOTIF_ID,
                            buildNotification(displayTitle, sub, pInt, pInt <= 0)
                        )
                    }
                }

                DownloadController.mutateDownloadState {
                    it.copy(progress = 100f, statusLine = "Saving to Downloads/AnomahDownloader...")
                }

                val actualMime = when (tempFile.extension.lowercase()) {
                    "mp3" -> "audio/mpeg"
                    "m4a" -> "audio/mp4"
                    "webm" -> if (format.isAudio) "audio/webm" else "video/webm"
                    "mkv" -> "video/x-matroska"
                    "opus" -> "audio/opus"
                    else -> format.mimeType
                }

                val published = MediaPublisher.publishToDownloads(applicationContext, tempFile, actualMime)
                val finalTitle = if (displayTitle == "Downloading media...") {
                    published.fileName.substringBeforeLast('.')
                } else displayTitle

                val record = DownloadRecord(
                    id = UUID.randomUUID().toString(),
                    title = finalTitle,
                    sourceUrl = url,
                    fileName = published.fileName,
                    contentUri = published.uri.toString(),
                    mimeType = actualMime,
                    formatBadge = format.shortBadge,
                    sizeBytes = published.sizeBytes,
                    timestampMs = System.currentTimeMillis()
                )

                DownloadController.addRecord(applicationContext, record)
                DownloadController.updateDownloadState(
                    ActiveDownloadState(
                        isDownloading = false,
                        progress = 100f,
                        statusLine = "Saved to Downloads/AnomahDownloader",
                        title = record.title,
                        formatBadge = record.formatBadge,
                        lastCompleted = record
                    )
                )
                DownloadNotifier.showCompleted(applicationContext, record.fileName)
            } catch (_: CancellationException) {
                DownloadController.updateDownloadState(
                    ActiveDownloadState(isDownloading = false, statusLine = "Cancelled")
                )
            } catch (e: Exception) {
                val msg = friendlyError(e.localizedMessage)
                DownloadController.updateDownloadState(
                    ActiveDownloadState(
                        isDownloading = false,
                        title = displayTitle,
                        formatBadge = format.shortBadge,
                        errorMessage = msg
                    )
                )
                DownloadNotifier.showError(applicationContext, msg)
            } finally {
                tempFile?.let { YtDlpEngine.cleanupWorkDir(it) }
                DownloadController.activeProcessId = null
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun startForegroundSafe(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else 0
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        percent: Int,
        indeterminate: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Background Downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun friendlyError(raw: String?): String {
        if (raw.isNullOrBlank()) return "Download failed. Try updating yt-dlp in the Engine tab."
        return when {
            raw.contains("DRM", ignoreCase = true) ->
                "This video is DRM-protected and cannot be downloaded."
            raw.contains("Private video", ignoreCase = true) ->
                "This video is private or requires sign-in."
            raw.contains("Video unavailable", ignoreCase = true) ->
                "This video is unavailable or removed."
            raw.contains("403", ignoreCase = true) || raw.contains("Forbidden", ignoreCase = true) ->
                "HTTP 403 Forbidden after retries. Update yt-dlp to Nightly in Engine tab or switch Wi-Fi/Data."
            raw.contains("Unable to extract", ignoreCase = true) || raw.contains("nsig", ignoreCase = true) ->
                "Site format changed. Tap Update yt-dlp (Nightly) in Engine tab."
            else -> raw.lineSequence().lastOrNull { it.isNotBlank() }?.take(180) ?: raw.take(180)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "anomah_downloads"
        private const val NOTIF_ID = 4042
        private const val ACTION_START = "com.anomah.downloader.START_DOWNLOAD"
        private const val ACTION_CANCEL = "com.anomah.downloader.CANCEL_DOWNLOAD"
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_FORMAT_ID = "extra_format_id"
        private const val EXTRA_EMBED_THUMB = "extra_embed_thumb"
        private const val EXTRA_TITLE = "extra_title"

        fun start(
            context: Context,
            url: String,
            format: DownloadFormat,
            embedThumbnail: Boolean,
            title: String
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_FORMAT_ID, format.id)
                putExtra(EXTRA_EMBED_THUMB, embedThumbnail)
                putExtra(EXTRA_TITLE, title)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
