package app.katari.sync.ui.handoff

import app.katari.sync.client.connection.SyncConnection
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock

/**
 * Whether to say that reading stays on this device until it is online: once for the whole app each time it goes offline,
 * rather than after every chapter of a long journey. It is due again once a sync went through in between.
 */
@Inject
@SingleIn(AppScope::class)
class SavedOfflineNotice(private val connection: SyncConnection) {
    private var toldAt: Long? = null

    /** Whether to say it now, which counts as having said it. */
    suspend fun isDue(): Boolean {
        val lastSyncedAt = connection.state().lastSyncedAt
        return toldAt.let { told -> told == null || (lastSyncedAt != null && lastSyncedAt > told) }
            .also { due -> if (due) toldAt = Clock.System.now().toEpochMilliseconds() }
    }
}
