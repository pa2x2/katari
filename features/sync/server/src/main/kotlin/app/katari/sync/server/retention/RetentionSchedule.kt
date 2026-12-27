package app.katari.sync.server.retention

import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.device.AccountDevices
import app.katari.sync.server.file.PartialFiles
import app.katari.sync.server.invite.Invites
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.message.DeviceMessages
import app.katari.sync.server.resetcode.ResetCodes
import app.katari.sync.server.storage.StorageThreads
import app.katari.sync.server.websession.WebSessions
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Runs every retention sweep when the server starts and every [interval] after. */
class RetentionSchedule(
    private val localTitles: LocalTitles,
    private val markers: DeletionMarkerRetention,
    private val files: UnreferencedFileRetention,
    private val partialFiles: PartialFiles,
    private val devices: AccountDevices,
    private val invites: Invites,
    private val resetCodes: ResetCodes,
    private val webSessions: WebSessions,
    private val messages: DeviceMessages,
    private val activity: AccountActivity,
    private val compaction: StorageCompaction,
    private val interval: Duration = 1.hours,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.retention")

    fun start(scope: CoroutineScope): Job = scope.launch(StorageThreads) {
        while (isActive) {
            sweep()
            delay(interval)
        }
    }

    private fun sweep() {
        // A failed sweep only delays removal until the next one, so it must not stop the schedule.
        runCatching {
            // Before the markers go, which tell a deletion that was cut short
            localTitles.finishDeletions()
            markers.sweep()
            val removedFiles = files.sweep()
            if (removedFiles > 0) log.info("Removed $removedFiles files no synced item uses any more")
            partialFiles.forgetAbandoned()
            devices.forgetExpiredLinkCodes()
            invites.forgetExpired()
            resetCodes.forgetExpired()
            webSessions.forgetExpired()
            messages.forgetExpired()
            activity.forgetOld()
            // Last, so it gets back what the sweeps before it freed.
            compaction.sweep()
        }.onFailure { log.error("Retention sweep failed", it) }
    }
}
