package com.anomah.downloader.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var updateChannel: EngineUpdateChannel
        get() = EngineUpdateChannel.fromId(prefs.getString(KEY_CHANNEL, EngineUpdateChannel.STABLE.id) ?: "stable")
        set(value) = prefs.edit().putString(KEY_CHANNEL, value.id).apply()

    var autoUpdateEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var lastUpdateCheckMs: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    var embedThumbnail: Boolean
        get() = prefs.getBoolean(KEY_EMBED_THUMBNAIL, true)
        set(value) = prefs.edit().putBoolean(KEY_EMBED_THUMBNAIL, value).apply()

    var selectedFormat: DownloadFormat
        get() = DownloadFormat.fromId(prefs.getString(KEY_FORMAT, DownloadFormat.P720.id) ?: "720p")
        set(value) = prefs.edit().putString(KEY_FORMAT, value.id).apply()

    var floatingBubbleEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_BUBBLE, false)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_BUBBLE, value).apply()

    fun shouldAutoUpdateNow(): Boolean {
        if (!autoUpdateEnabled) return false
        val elapsed = System.currentTimeMillis() - lastUpdateCheckMs
        return elapsed >= AUTO_UPDATE_INTERVAL_MS
    }

    fun getHistory(): List<DownloadRecord> {
        val raw = prefs.getString(KEY_HISTORY, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DownloadRecord(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            sourceUrl = obj.optString("sourceUrl", ""),
                            fileName = obj.getString("fileName"),
                            contentUri = obj.getString("contentUri"),
                            mimeType = obj.getString("mimeType"),
                            formatBadge = obj.getString("formatBadge"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            timestampMs = obj.optLong("timestampMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHistory(records: List<DownloadRecord>) {
        val arr = JSONArray()
        records.take(150).forEach { record ->
            arr.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("title", record.title)
                    put("sourceUrl", record.sourceUrl)
                    put("fileName", record.fileName)
                    put("contentUri", record.contentUri)
                    put("mimeType", record.mimeType)
                    put("formatBadge", record.formatBadge)
                    put("sizeBytes", record.sizeBytes)
                    put("timestampMs", record.timestampMs)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "anomah_downloader_prefs"
        private const val KEY_CHANNEL = "ytdlp_channel"
        private const val KEY_AUTO_UPDATE = "auto_update_enabled"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
        private const val KEY_EMBED_THUMBNAIL = "embed_thumbnail"
        private const val KEY_FORMAT = "selected_format"
        private const val KEY_FLOATING_BUBBLE = "floating_bubble_enabled"
        private const val KEY_HISTORY = "download_history_json"
        private const val AUTO_UPDATE_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L // Weekly
    }
}
