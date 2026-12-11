package tachiyomi.domain.backup.service

import app.katari.core.common.platform.PlatformFacility
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.storage.DocumentUri

@PlatformFacility
interface BackupRestoreRunner {
    suspend fun isRunning(): Boolean

    /** Restores the backup document at [uri], unless a restore already runs. */
    fun start(uri: DocumentUri, options: RestoreOptions, sync: Boolean = false)

    fun stop()

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "BackupRestore"
    }
}
