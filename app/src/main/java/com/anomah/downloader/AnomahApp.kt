package com.anomah.downloader

import android.app.Application
import com.anomah.downloader.engine.DownloadNotifier

class AnomahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadNotifier.ensureChannel(this)
    }
}
