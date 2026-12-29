package app.katari.sync.host

import app.katari.sync.client.restore.RestoreStamping
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.restore.RollbackScope
import eu.kanade.tachiyomi.data.backup.restore.SyncedRestore

/** Backup restores reaching the sync account through the sync client's stamping. */
@Inject
@ContributesBinding(AppScope::class)
class SyncReachingRestore(
    private val stamping: RestoreStamping,
) : SyncedRestore {
    override suspend fun onThisDevice(
        backupCreatedAt: Long,
        bringBackRemoved: Boolean,
        restore: suspend () -> Unit,
    ): Int = stamping.restoreOnThisDevice(backupCreatedAt, bringBackRemoved, restore)

    override suspend fun <T> rollingBackAccount(scope: RollbackScope, restore: suspend () -> T): T =
        stamping.rollBack(scope, restore)
}
