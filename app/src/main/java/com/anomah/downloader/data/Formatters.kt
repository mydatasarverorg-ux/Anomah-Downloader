package com.anomah.downloader.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds < 0L) return ""
        val m = etaSeconds / 60
        val s = etaSeconds % 60
        return if (m > 0) "${m}m ${s}s left" else "${s}s left"
    }

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Never"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        return fmt.format(Date(timestampMs))
    }

    fun extractFirstUrl(text: String): String? {
        val regex = Regex("https?://\\S+")
        return regex.find(text)?.value?.trimEnd('.', ',', ')', ']', '>', '"', '\'')
    }
}
