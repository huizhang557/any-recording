package com.example.any_recording

import android.app.Application
import com.example.any_recording.data.VersionDownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AnyRecordingApplication : Application() {
    val applicationScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    val versionDownloadManager: VersionDownloadManager by lazy { VersionDownloadManager(this, applicationScope) }

    override fun onCreate() {
        super.onCreate()
        versionDownloadManager
    }
}
