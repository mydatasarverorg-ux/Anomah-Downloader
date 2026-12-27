package com.anomah.downloader.data

enum class DownloadFormat(
    val id: String,
    val label: String,
    val shortBadge: String,
    val isAudio: Boolean,
    val formatSelector: String,
    val extension: String,
    val mimeType: String
) {
    BEST(
        id = "best",
        label = "Best Video",
        shortBadge = "BEST",
        isAudio = false,
        formatSelector = "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    P1080(
        id = "1080p",
        label = "1080p Full HD",
        shortBadge = "1080p",
        isAudio = false,
        formatSelector = "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[height<=1080]/best",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    P720(
        id = "720p",
        label = "720p HD",
        shortBadge = "720p",
        isAudio = false,
        formatSelector = "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=720]+bestaudio/best[height<=720]/best",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    P480(
        id = "480p",
        label = "480p SD",
        shortBadge = "480p",
        isAudio = false,
        formatSelector = "bestvideo[height<=480][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=480]+bestaudio/best[height<=480]/best",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    P360(
        id = "360p",
        label = "360p Light",
        shortBadge = "360p",
        isAudio = false,
        formatSelector = "bestvideo[height<=360][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=360]+bestaudio/best[height<=360]/18/best",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    MP3(
        id = "mp3",
        label = "MP3 Audio",
        shortBadge = "MP3",
        isAudio = true,
        formatSelector = "bestaudio/best",
        extension = "mp3",
        mimeType = "audio/mpeg"
    ),
    M4A(
        id = "m4a",
        label = "M4A Audio",
        shortBadge = "M4A",
        isAudio = true,
        formatSelector = "bestaudio[ext=m4a]/bestaudio/best",
        extension = "m4a",
        mimeType = "audio/mp4"
    );

    companion object {
        fun fromId(id: String): DownloadFormat =
            entries.firstOrNull { it.id == id } ?: P720
    }
}

enum class EngineUpdateChannel(val id: String, val label: String, val description: String) {
    STABLE("stable", "Stable", "Recommended official releases"),
    NIGHTLY("nightly", "Nightly", "Fastest YouTube & site fixes");

    companion object {
        fun fromId(id: String): EngineUpdateChannel =
            entries.firstOrNull { it.id == id } ?: STABLE
    }
}

data class VideoMetadata(
    val url: String,
    val title: String,
    val uploader: String,
    val durationSeconds: Int,
    val thumbnailUrl: String?,
    val extractor: String
)

data class DownloadRecord(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val fileName: String,
    val contentUri: String,
    val mimeType: String,
    val formatBadge: String,
    val sizeBytes: Long,
    val timestampMs: Long
)

sealed interface EngineInitState {
    data object Initializing : EngineInitState
    data class Ready(val ytDlpVersion: String, val ffmpegReady: Boolean) : EngineInitState
    data class Error(val message: String) : EngineInitState
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Checking(val statusText: String = "Checking latest version...", val progress: Float = -1f) : UpdateState
    data class Success(val message: String, val version: String) : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data class Failed(val message: String) : UpdateState
}

data class ActiveDownloadState(
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val etaSeconds: Long = -1L,
    val statusLine: String = "",
    val title: String = "",
    val formatBadge: String = "",
    val lastCompleted: DownloadRecord? = null,
    val errorMessage: String? = null
)
