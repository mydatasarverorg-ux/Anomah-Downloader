package com.anomah.downloader.engine

import android.content.Context
import com.anomah.downloader.data.ActiveDownloadState
import com.anomah.downloader.data.AppPreferences
import com.anomah.downloader.data.DownloadRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared singleton state bridging the background DownloadService, MainActivity,
 * and QuickShareActivity so progress and history stay synchronized everywhere.
 */
object DownloadController {

    private val _downloadState = MutableStateFlow(ActiveDownloadState())
    val downloadState: StateFlow<ActiveDownloadState> = _downloadState.asStateFlow()

    private val _history = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val history: StateFlow<List<DownloadRecord>> = _history.asStateFlow()

    @Volatile
    var activeProcessId: String? = null

    fun ensureHistoryLoaded(context: Context) {
        if (_history.value.isEmpty()) {
            _history.value = AppPreferences(context.applicationContext).getHistory()
        }
    }

    fun updateDownloadState(state: ActiveDownloadState) {
        _downloadState.value = state
    }

    fun mutateDownloadState(transform: (ActiveDownloadState) -> ActiveDownloadState) {
        _downloadState.value = transform(_downloadState.value)
    }

    fun addRecord(context: Context, record: DownloadRecord) {
        val prefs = AppPreferences(context.applicationContext)
        val current = _history.value.ifEmpty { prefs.getHistory() }
        val updated = listOf(record) + current
        prefs.saveHistory(updated)
        _history.value = updated
    }

    fun removeRecord(context: Context, recordId: String) {
        val prefs = AppPreferences(context.applicationContext)
        val updated = _history.value.filterNot { it.id == recordId }
        prefs.saveHistory(updated)
        _history.value = updated
    }
}
