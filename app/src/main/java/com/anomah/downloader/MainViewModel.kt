package com.anomah.downloader

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anomah.downloader.data.ActiveDownloadState
import com.anomah.downloader.data.AppPreferences
import com.anomah.downloader.data.DownloadFormat
import com.anomah.downloader.data.DownloadRecord
import com.anomah.downloader.data.EngineInitState
import com.anomah.downloader.data.EngineUpdateChannel
import com.anomah.downloader.data.MediaPublisher
import com.anomah.downloader.data.UpdateState
import com.anomah.downloader.data.VideoMetadata
import com.anomah.downloader.engine.DownloadController
import com.anomah.downloader.engine.DownloadService
import com.anomah.downloader.engine.FloatingBubbleService
import com.anomah.downloader.engine.YtDlpEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val engineInitState: EngineInitState = EngineInitState.Initializing,
    val updateState: UpdateState = UpdateState.Idle,
    val updateChannel: EngineUpdateChannel = EngineUpdateChannel.STABLE,
    val autoUpdateEnabled: Boolean = false,
    val floatingBubbleEnabled: Boolean = false,
    val lastUpdateCheckMs: Long = 0L,
    val urlInput: String = "",
    val selectedFormat: DownloadFormat = DownloadFormat.P720,
    val embedThumbnail: Boolean = true,
    val isFetchingInfo: Boolean = false,
    val metadata: VideoMetadata? = null,
    val infoError: String? = null,
    val downloadState: ActiveDownloadState = ActiveDownloadState(),
    val history: List<DownloadRecord> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val prefs = AppPreferences(appContext)

    private val _uiState = MutableStateFlow(
        MainUiState(
            updateChannel = prefs.updateChannel,
            autoUpdateEnabled = prefs.autoUpdateEnabled,
            floatingBubbleEnabled = prefs.floatingBubbleEnabled && Settings.canDrawOverlays(appContext),
            lastUpdateCheckMs = prefs.lastUpdateCheckMs,
            selectedFormat = prefs.selectedFormat,
            embedThumbnail = prefs.embedThumbnail,
            history = prefs.getHistory()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null

    init {
        DownloadController.ensureHistoryLoaded(appContext)
        viewModelScope.launch {
            DownloadController.downloadState.collect { dl ->
                _uiState.update { it.copy(downloadState = dl) }
            }
        }
        viewModelScope.launch {
            DownloadController.history.collect { list ->
                _uiState.update { it.copy(history = list) }
            }
        }
        initializeEngine()
        if (prefs.floatingBubbleEnabled && Settings.canDrawOverlays(appContext)) {
            FloatingBubbleService.start(appContext)
        }
    }

    fun initializeEngine() {
        viewModelScope.launch {
            _uiState.update { it.copy(engineInitState = EngineInitState.Initializing) }
            try {
                val result = YtDlpEngine.ensureInitialized(appContext)
                _uiState.update {
                    it.copy(
                        engineInitState = EngineInitState.Ready(
                            ytDlpVersion = result.ytDlpVersion,
                            ffmpegReady = result.ffmpegReady
                        )
                    )
                }
                if (prefs.shouldAutoUpdateNow()) {
                    checkForEngineUpdate(silentIfUpToDate = true)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        engineInitState = EngineInitState.Error(
                            e.localizedMessage ?: "Failed to initialize yt-dlp engine"
                        )
                    )
                }
            }
        }
    }

    fun onUrlChange(newValue: String) {
        _uiState.update {
            val clearedMeta = if (newValue.trim() != it.metadata?.url) null else it.metadata
            it.copy(
                urlInput = newValue,
                metadata = clearedMeta,
                infoError = null
            )
        }
    }

    fun clearUrl() {
        fetchJob?.cancel()
        _uiState.update {
            it.copy(
                urlInput = "",
                metadata = null,
                infoError = null,
                isFetchingInfo = false
            )
        }
    }

    fun acceptSharedUrl(url: String) {
        _uiState.update {
            it.copy(
                urlInput = url,
                metadata = null,
                infoError = null
            )
        }
        fetchVideoInfo()
    }

    fun selectFormat(format: DownloadFormat) {
        prefs.selectedFormat = format
        _uiState.update { it.copy(selectedFormat = format) }
    }

    fun toggleEmbedThumbnail(enabled: Boolean) {
        prefs.embedThumbnail = enabled
        _uiState.update { it.copy(embedThumbnail = enabled) }
    }

    fun selectUpdateChannel(channel: EngineUpdateChannel) {
        prefs.updateChannel = channel
        _uiState.update { it.copy(updateChannel = channel) }
    }

    fun toggleAutoUpdate(enabled: Boolean) {
        prefs.autoUpdateEnabled = enabled
        _uiState.update { it.copy(autoUpdateEnabled = enabled) }
    }

    fun setFloatingBubble(enabled: Boolean, activityContext: Context) {
        if (enabled) {
            if (!Settings.canDrawOverlays(appContext)) {
                Toast.makeText(
                    activityContext,
                    "Allow 'Display over other apps' to enable the floating button",
                    Toast.LENGTH_LONG
                ).show()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${appContext.packageName}")
                )
                activityContext.startActivity(intent)
                return
            }
            prefs.floatingBubbleEnabled = true
            FloatingBubbleService.start(appContext)
            _uiState.update { it.copy(floatingBubbleEnabled = true) }
        } else {
            prefs.floatingBubbleEnabled = false
            FloatingBubbleService.stop(appContext)
            _uiState.update { it.copy(floatingBubbleEnabled = false) }
        }
    }

    fun syncBubbleState() {
        val active = prefs.floatingBubbleEnabled && Settings.canDrawOverlays(appContext)
        _uiState.update { it.copy(floatingBubbleEnabled = active) }
    }

    fun checkForEngineUpdate(silentIfUpToDate: Boolean = false) {
        if (_uiState.value.updateState is UpdateState.Checking) return
        if (_uiState.value.downloadState.isDownloading) {
            _uiState.update {
                it.copy(updateState = UpdateState.Failed("Wait for the active download to finish before updating."))
            }
            return
        }

        val channel = _uiState.value.updateChannel
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateState.Checking("Checking latest ${channel.label} release...")) }
            val result = YtDlpEngine.updateEngine(appContext, channel) { statusText, progress ->
                _uiState.update { cur ->
                    if (cur.updateState is UpdateState.Checking) {
                        cur.copy(updateState = UpdateState.Checking(statusText, progress))
                    } else cur
                }
            }
            val now = System.currentTimeMillis()
            if (result.status != YtDlpEngine.UpdateOutcome.FAILED) {
                prefs.lastUpdateCheckMs = now
            }

            _uiState.update { state ->
                val updatedInit = when (val cur = state.engineInitState) {
                    is EngineInitState.Ready -> cur.copy(ytDlpVersion = result.version)
                    else -> EngineInitState.Ready(result.version, ffmpegReady = false)
                }
                val newUpdateState = when (result.status) {
                    YtDlpEngine.UpdateOutcome.UPDATED -> UpdateState.Success(result.message, result.version)
                    YtDlpEngine.UpdateOutcome.ALREADY_UP_TO_DATE ->
                        if (silentIfUpToDate) UpdateState.Idle else UpdateState.UpToDate(result.version)
                    YtDlpEngine.UpdateOutcome.FAILED -> UpdateState.Failed(result.message)
                }
                state.copy(
                    engineInitState = updatedInit,
                    updateState = newUpdateState,
                    lastUpdateCheckMs = if (result.status != YtDlpEngine.UpdateOutcome.FAILED) now else state.lastUpdateCheckMs
                )
            }
        }
    }

    fun fetchVideoInfo() {
        val url = _uiState.value.urlInput.trim()
        if (!isValidHttpUrl(url)) {
            _uiState.update { it.copy(infoError = "Enter a valid http/https video link.") }
            return
        }
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isFetchingInfo = true, infoError = null, metadata = null) }
            try {
                val info = YtDlpEngine.fetchMetadata(appContext, url)
                _uiState.update { it.copy(isFetchingInfo = false, metadata = info, infoError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isFetchingInfo = false,
                        infoError = friendlyError(e.localizedMessage)
                    )
                }
            }
        }
    }

    fun startDownload() {
        val state = _uiState.value
        val url = state.urlInput.trim()
        if (!isValidHttpUrl(url)) {
            DownloadController.updateDownloadState(
                ActiveDownloadState(errorMessage = "Paste a valid video link first.")
            )
            return
        }
        if (state.downloadState.isDownloading) return
        if (state.updateState is UpdateState.Checking) {
            DownloadController.updateDownloadState(
                ActiveDownloadState(errorMessage = "Wait while yt-dlp finishes updating.")
            )
            return
        }

        val displayTitle = state.metadata?.title ?: "Downloading media..."
        DownloadService.start(
            context = appContext,
            url = url,
            format = state.selectedFormat,
            embedThumbnail = state.embedThumbnail,
            title = displayTitle
        )
    }

    fun cancelActiveDownload() {
        DownloadService.cancel(appContext)
    }

    fun dismissDownloadBanner() {
        DownloadController.updateDownloadState(ActiveDownloadState())
    }

    fun openMedia(context: Context, record: DownloadRecord) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(record.contentUri), record.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
        } catch (_: Exception) {
            Toast.makeText(context, "No app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareMedia(context: Context, record: DownloadRecord) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = record.mimeType
                putExtra(Intent.EXTRA_STREAM, Uri.parse(record.contentUri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share media"))
        } catch (_: Exception) {
            Toast.makeText(context, "Could not share this file", Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteRecord(record: DownloadRecord, deleteFileFromDevice: Boolean = true) {
        if (deleteFileFromDevice) {
            MediaPublisher.deletePublishedFile(appContext, record.contentUri)
        }
        DownloadController.removeRecord(appContext, record.id)
    }

    private fun isValidHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun friendlyError(raw: String?): String {
        if (raw.isNullOrBlank()) return "Could not process link. Try updating yt-dlp in Engine."
        return when {
            raw.contains("DRM", ignoreCase = true) ->
                "DRM-protected videos are not supported."
            raw.contains("Private video", ignoreCase = true) ->
                "This video is private or requires sign-in."
            raw.contains("Video unavailable", ignoreCase = true) ->
                "This video is unavailable or removed."
            raw.contains("403", ignoreCase = true) || raw.contains("Forbidden", ignoreCase = true) ->
                "HTTP 403. You can still tap Download to trigger automatic fallback, or update yt-dlp to Nightly."
            else -> raw.lineSequence().lastOrNull { it.isNotBlank() }?.take(160) ?: raw.take(160)
        }
    }
}
