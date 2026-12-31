package com.example.any_recording

import android.app.Application
import com.example.any_recording.data.StoragePreferences
import com.example.any_recording.data.ensureDefaultPublicDirectories
import com.example.any_recording.data.VersionDownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AnyRecordingApplication : Application() {
    val applicationScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    val versionDownloadManager: VersionDownloadManager by lazy { VersionDownloadManager(this, applicationScope) }

    override fun onCreate() {
        super.onCreate()
        versionDownloadManager
        applicationScope.launch(Dispatchers.IO) {
            val storage = StoragePreferences(this@AnyRecordingApplication)
            if (storage.rootTreeUri() == null) {
                storage.setBackupTreeUri(null)
                storage.setApkTreeUri(null)
                return@launch
            }
            val root = storage.rootTreeUri() ?: return@launch
            runCatching { ensureDefaultPublicDirectories(this@AnyRecordingApplication, root) }
                .onSuccess { directories ->
                    storage.setRootTreeUri(directories.rootTreeUri)
                    storage.setBackupTreeUri(directories.backupTreeUri)
                    storage.setApkTreeUri(directories.apkTreeUri)
                }
                .onFailure {
                    // A revoked SAF grant must remain visibly unavailable; never fall back to app-private storage.
                    storage.setRootTreeUri(null)
                    storage.setBackupTreeUri(null)
                    storage.setApkTreeUri(null)
                }
        }
    }
}
