package com.anomah.downloader.engine

import android.content.Context
import com.anomah.downloader.data.DownloadFormat
import com.anomah.downloader.data.EngineUpdateChannel
import com.anomah.downloader.data.VideoMetadata
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object YtDlpEngine {

    private const val ACTIVE_PROCESS_PREFIX = "anomah_dl_"
    private const val YTDLP_PREFS_NAME = "youtubedl-android"
    private const val KEY_DLP_VERSION = "dlpVersion"
    private const val KEY_DLP_VERSION_NAME = "dlpVersionName"
    private const val USER_AGENT = "AnomahDownloader/1.1.0 (Android)"
    private const val MIN_VALID_BINARY_BYTES = 500_000L

    private const val STABLE_REPO = "yt-dlp/yt-dlp"
    private const val NIGHTLY_REPO = "yt-dlp/yt-dlp-nightly-builds"

    @Volatile
    private var initialized = false

    @Volatile
    private var ffmpegReady = false

    data class InitResult(
        val ytDlpVersion: String,
        val ffmpegReady: Boolean
    )

    data class UpdateResult(
        val status: UpdateOutcome,
        val version: String,
        val message: String
    )

    enum class UpdateOutcome {
        UPDATED,
        ALREADY_UP_TO_DATE,
        FAILED
    }

    suspend fun ensureInitialized(context: Context): InitResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!initialized) {
            YoutubeDL.getInstance().init(appContext)
            initialized = true
        }
        if (!ffmpegReady) {
            try {
                FFmpeg.getInstance().init(appContext)
                ffmpegReady = true
            } catch (_: Exception) {
                ffmpegReady = false
            }
        }
        InitResult(
            ytDlpVersion = getCurrentVersion(appContext),
            ffmpegReady = ffmpegReady
        )
    }

    fun getCurrentVersion(context: Context): String {
        val appContext = context.applicationContext
        return try {
            val v = YoutubeDL.getInstance().version(appContext)
            if (!v.isNullOrBlank()) v else "Bundled"
        } catch (_: Exception) {
            "Bundled"
        }
    }

    /**
     * Direct, rate-limit-free GitHub updater that avoids youtubedl-android's fragile
     * 5s/10s timeout & unauthenticated api.github.com call (which often gets HTTP 403
     * on shared mobile/CG-NAT networks).
     *
     * Writes to the exact binary path & SharedPreferences used by youtubedl-android:
     *   - <noBackupFilesDir>/youtubedl-android/yt-dlp/yt-dlp
     *   - SharedPreferences("youtubedl-android"): dlpVersion, dlpVersionName
     */
    suspend fun updateEngine(
        context: Context,
        channel: EngineUpdateChannel,
        onProgress: (statusText: String, progress: Float) -> Unit = { _, _ -> }
    ): UpdateResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        try {
            if (!initialized) {
                onProgress("Initializing engine...", -1f)
                YoutubeDL.getInstance().init(appContext)
                initialized = true
            }

            val repo = when (channel) {
                EngineUpdateChannel.STABLE -> STABLE_REPO
                EngineUpdateChannel.NIGHTLY -> NIGHTLY_REPO
            }

            onProgress("Checking latest ${channel.label} release...", -1f)
            val latestTag = resolveLatestTag(repo)
                ?: throw IOException("Could not find latest yt-dlp version tag from GitHub.")

            val prefs = appContext.getSharedPreferences(YTDLP_PREFS_NAME, Context.MODE_PRIVATE)
            val currentTag = prefs.getString(KEY_DLP_VERSION, null)
            val targetDir = File(File(appContext.noBackupFilesDir, "youtubedl-android"), "yt-dlp")
            val targetFile = File(targetDir, "yt-dlp")

            val fileHealthy = targetFile.exists() && targetFile.length() >= MIN_VALID_BINARY_BYTES
            if (currentTag == latestTag && fileHealthy) {
                return@withContext UpdateResult(
                    status = UpdateOutcome.ALREADY_UP_TO_DATE,
                    version = latestTag,
                    message = "Already on latest ${channel.label} ($latestTag)"
                )
            }

            val downloadUrl = "https://github.com/$repo/releases/download/$latestTag/yt-dlp"
            val tempFile = File(appContext.cacheDir, "yt-dlp-$latestTag.tmp")

            downloadWithRetry(
                url = downloadUrl,
                destFile = tempFile,
                maxAttempts = 3
            ) { downloaded, total ->
                val mbDone = downloaded / (1024f * 1024f)
                if (total > 0L) {
                    val mbTotal = total / (1024f * 1024f)
                    val pct = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    onProgress(
                        String.format("Downloading %s... %d%% (%.1f / %.1f MB)", latestTag, (pct * 100).toInt(), mbDone, mbTotal),
                        pct
                    )
                } else {
                    onProgress(
                        String.format("Downloading %s... %.1f MB", latestTag, mbDone),
                        -1f
                    )
                }
            }

            onProgress("Verifying & installing yt-dlp...", -1f)
            verifyYtDlpBinary(tempFile)

            if (!targetDir.exists()) targetDir.mkdirs()
            val stagedFile = File(targetDir, "yt-dlp.new")
            val backupFile = File(targetDir, "yt-dlp.bak")

            tempFile.inputStream().use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            stagedFile.setReadable(true, false)
            stagedFile.setExecutable(true, false)
            tempFile.delete()

            if (backupFile.exists()) backupFile.delete()
            if (targetFile.exists()) {
                if (!targetFile.renameTo(backupFile)) {
                    targetFile.delete()
                }
            }
            if (!stagedFile.renameTo(targetFile)) {
                stagedFile.copyTo(targetFile, overwrite = true)
                stagedFile.delete()
            }
            targetFile.setReadable(true, false)
            targetFile.setExecutable(true, false)
            if (backupFile.exists()) backupFile.delete()

            // Verify final binary
            if (!targetFile.exists() || targetFile.length() < MIN_VALID_BINARY_BYTES) {
                throw IOException("Failed to install updated yt-dlp binary.")
            }

            prefs.edit()
                .putString(KEY_DLP_VERSION, latestTag)
                .putString(KEY_DLP_VERSION_NAME, "yt-dlp $latestTag")
                .apply()

            UpdateResult(
                status = UpdateOutcome.UPDATED,
                version = latestTag,
                message = "Updated yt-dlp (${channel.label}) to $latestTag"
            )
        } catch (directError: Exception) {
            val detail = directError.localizedMessage ?: directError.javaClass.simpleName
            UpdateResult(
                status = UpdateOutcome.FAILED,
                version = getCurrentVersion(appContext),
                message = "Update failed: $detail"
            )
        }
    }

    /**
     * Resolves the latest release tag via HTTP 302 Location header first
     * (bypasses api.github.com 60 req/hr per-IP rate limits on mobile networks),
     * then falls back to GitHub REST API with proper User-Agent header.
     */
    private fun resolveLatestTag(repo: String): String? {
        // Method 1: Redirect Location header (no API rate limit!)
        try {
            val conn = (URL("https://github.com/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "HEAD"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "*/*")
            }
            try {
                conn.connect()
                val code = conn.responseCode
                val location = conn.getHeaderField("Location")
                if ((code in 300..399) && !location.isNullOrBlank() && location.contains("/tag/")) {
                    val tag = location.substringAfterLast("/tag/").substringBefore('?').substringBefore('#').trim()
                    if (tag.isNotEmpty()) return tag
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            // Fall through to GET redirect check / API fallback
        }

        // Method 2: GET without redirect (some proxies/CDNs block HEAD)
        try {
            val conn = (URL("https://github.com/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                conn.connect()
                val code = conn.responseCode
                val location = conn.getHeaderField("Location")
                if ((code in 300..399) && !location.isNullOrBlank() && location.contains("/tag/")) {
                    val tag = location.substringAfterLast("/tag/").substringBefore('?').substringBefore('#').trim()
                    if (tag.isNotEmpty()) return tag
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            // Fall through to GitHub REST API
        }

        // Method 3: GitHub REST API fallback (with User-Agent + generous timeouts)
        val apiConn = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        return try {
            val code = apiConn.responseCode
            if (code !in 200..299) {
                throw IOException("GitHub returned HTTP $code while checking updates.")
            }
            val body = apiConn.inputStream.bufferedReader().use { it.readText() }
            val tag = JSONObject(body).optString("tag_name", "").trim()
            tag.ifEmpty { null }
        } finally {
            apiConn.disconnect()
        }
    }

    private fun downloadWithRetry(
        url: String,
        destFile: File,
        maxAttempts: Int,
        onBytes: (downloaded: Long, total: Long) -> Unit
    ) {
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            try {
                if (destFile.exists()) destFile.delete()
                downloadFollowingRedirects(url, destFile, onBytes)
                return
            } catch (e: Exception) {
                lastError = e
                if (destFile.exists()) destFile.delete()
                if (attempt < maxAttempts) {
                    Thread.sleep(1000L * attempt)
                }
            }
        }
        throw lastError ?: IOException("Download failed after $maxAttempts attempts.")
    }

    private fun downloadFollowingRedirects(
        startUrl: String,
        destFile: File,
        onBytes: (downloaded: Long, total: Long) -> Unit
    ) {
        var currentUrl = startUrl
        for (hop in 0 until 6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/octet-stream,*/*")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("Redirect (HTTP $code) missing Location header.")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    throw IOException("GitHub download returned HTTP $code")
                }

                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(32 * 1024)
                var lastEmitTime = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 120L || (totalBytes > 0 && downloaded >= totalBytes)) {
                                lastEmitTime = now
                                onBytes(downloaded, totalBytes)
                            }
                        }
                    }
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Too many redirects while downloading yt-dlp.")
    }

    private fun verifyYtDlpBinary(file: File) {
        if (!file.exists() || file.length() < MIN_VALID_BINARY_BYTES) {
            throw IOException("Downloaded file is incomplete (${file.length()} bytes).")
        }
        val header = ByteArray(32)
        val count = file.inputStream().use { it.read(header) }
        val headerText = if (count > 0) String(header, 0, count, Charsets.ISO_8859_1) else ""
        val looksValid = headerText.startsWith("#!") ||
            (count >= 4 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte())
        if (!looksValid) {
            throw IOException("Downloaded file is not a valid yt-dlp archive.")
        }
    }

    suspend fun fetchMetadata(context: Context, url: String): VideoMetadata =
        withContext(Dispatchers.IO) {
            ensureInitialized(context)
            val request = YoutubeDLRequest(url.trim()).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val info = YoutubeDL.getInstance().getInfo(request)
            VideoMetadata(
                url = url.trim(),
                title = info.title?.takeIf { it.isNotBlank() } ?: "Untitled video",
                uploader = info.uploader?.takeIf { it.isNotBlank() } ?: "Unknown creator",
                durationSeconds = info.duration,
                thumbnailUrl = info.thumbnail?.takeIf { it.isNotBlank() },
                extractor = info.extractor?.takeIf { it.isNotBlank() } ?: "Web"
            )
        }

    private data class DownloadStrategy(
        val label: String,
        val formatSelector: String,
        val clearCache: Boolean,
        val playerClientArgs: String?
    )

    suspend fun downloadMedia(
        context: Context,
        url: String,
        format: DownloadFormat,
        embedThumbnail: Boolean,
        processId: String,
        onProgress: (percent: Float, etaSeconds: Long, line: String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        ensureInitialized(context)

        val baseWorkDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "work")
        val jobDir = File(baseWorkDir, processId)
        val trimmedUrl = url.trim()
        val isYouTube = trimmedUrl.contains("youtube.com", ignoreCase = true) ||
            trimmedUrl.contains("youtu.be", ignoreCase = true)

        val strategies = if (isYouTube) {
            buildList {
                add(
                    DownloadStrategy(
                        label = "Default",
                        formatSelector = format.formatSelector,
                        clearCache = false,
                        playerClientArgs = null
                    )
                )
                add(
                    DownloadStrategy(
                        label = "Mobile client (android, ios, web_safari)",
                        formatSelector = format.formatSelector,
                        clearCache = true,
                        playerClientArgs = "youtube:player_client=android,ios,web_safari,mweb"
                    )
                )
                add(
                    DownloadStrategy(
                        label = "TV / VR client (missing_pot)",
                        formatSelector = format.formatSelector,
                        clearCache = true,
                        playerClientArgs = "youtube:player_client=tv_simply,android_vr,mweb;formats=missing_pot"
                    )
                )
                if (!format.isAudio) {
                    add(
                        DownloadStrategy(
                            label = "Safe MP4 fallback",
                            formatSelector = "best[ext=mp4]/18/best",
                            clearCache = true,
                            playerClientArgs = "youtube:player_client=android,web_safari,tv_simply"
                        )
                    )
                }
            }
        } else {
            listOf(
                DownloadStrategy(
                    label = "Default",
                    formatSelector = format.formatSelector,
                    clearCache = false,
                    playerClientArgs = null
                ),
                DownloadStrategy(
                    label = "Retry with fresh cache",
                    formatSelector = if (format.isAudio) format.formatSelector else "best[ext=mp4]/best",
                    clearCache = true,
                    playerClientArgs = null
                )
            )
        }

        var lastException: Exception? = null
        for ((index, strategy) in strategies.withIndex()) {
            if (index > 0) {
                onProgress(0f, -1L, "HTTP 403 / blocked — retrying (${index + 1}/${strategies.size}: ${strategy.label})...")
            }
            if (jobDir.exists()) jobDir.deleteRecursively()
            jobDir.mkdirs()

            val outputTemplate = "${jobDir.absolutePath}/%(title).90B.%(ext)s"
            val request = YoutubeDLRequest(trimmedUrl).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--restrict-filenames")
                addOption("--force-ipv4")
                addOption("--geo-bypass")
                addOption("--retries", 5)
                addOption("--fragment-retries", 5)
                addOption("--file-access-retries", 3)
                if (isYouTube) {
                    addOption("--remote-components", "ejs:github")
                }
                if (strategy.clearCache) {
                    addOption("--rm-cache-dir")
                }
                if (strategy.playerClientArgs != null) {
                    addOption("--extractor-args", strategy.playerClientArgs)
                }
                addOption("-f", strategy.formatSelector)
                addOption("-o", outputTemplate)

                if (format.isAudio) {
                    if (ffmpegReady) {
                        addOption("-x")
                        if (format == DownloadFormat.MP3) {
                            addOption("--audio-format", "mp3")
                            addOption("--audio-quality", "192K")
                        } else {
                            addOption("--audio-format", "m4a")
                            addOption("--audio-quality", "0")
                        }
                        if (embedThumbnail) {
                            addOption("--embed-thumbnail")
                        }
                    }
                } else {
                    if (ffmpegReady) {
                        addOption("--merge-output-format", "mp4")
                    }
                }
            }

            try {
                YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                    onProgress(progress.coerceIn(0f, 100f), etaInSeconds, line)
                }

                val produced = jobDir.listFiles()
                    ?.filter { file ->
                        file.isFile &&
                            !file.name.endsWith(".part") &&
                            !file.name.endsWith(".ytdl") &&
                            !file.name.endsWith(".temp") &&
                            !file.name.endsWith(".webp") &&
                            !file.name.endsWith(".jpg") &&
                            !file.name.endsWith(".png")
                    }
                    ?.maxByOrNull { it.length() }

                if (produced != null && produced.length() > 0L) {
                    return@withContext produced
                }
                throw IllegalStateException("Download completed, but no media file was produced.")
            } catch (e: Exception) {
                lastException = e
                val msg = e.localizedMessage.orEmpty()
                val wasCancelled = msg.contains("Interrupted", ignoreCase = true) ||
                    msg.contains("cancelled", ignoreCase = true) ||
                    msg.contains("Process was killed", ignoreCase = true)
                val isPermanent = msg.contains("DRM", ignoreCase = true) ||
                    msg.contains("Private video", ignoreCase = true) ||
                    msg.contains("Video unavailable", ignoreCase = true)

                val shouldRetry = !wasCancelled && !isPermanent && (
                    msg.contains("403", ignoreCase = true) ||
                        msg.contains("Forbidden", ignoreCase = true) ||
                        msg.contains("Requested format", ignoreCase = true) ||
                        msg.contains("Signature", ignoreCase = true) ||
                        msg.contains("nsig", ignoreCase = true) ||
                        msg.contains("Unable to extract", ignoreCase = true) ||
                        msg.contains("Sign in to confirm", ignoreCase = true) ||
                        msg.contains("no media file", ignoreCase = true)
                    )

                if (!shouldRetry || index == strategies.lastIndex) {
                    if (jobDir.exists()) jobDir.deleteRecursively()
                    throw e
                }
            }
        }

        throw lastException ?: IllegalStateException("Download failed.")
    }

    fun cancelDownload(processId: String): Boolean {
        return try {
            YoutubeDL.getInstance().destroyProcessById(processId)
        } catch (_: Exception) {
            false
        }
    }

    fun newProcessId(): String = "$ACTIVE_PROCESS_PREFIX${System.currentTimeMillis()}"

    fun cleanupWorkDir(file: File) {
        try {
            val parent = file.parentFile
            if (parent != null && parent.name.startsWith(ACTIVE_PROCESS_PREFIX)) {
                parent.deleteRecursively()
            } else {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
