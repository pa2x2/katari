package eu.kanade.tachiyomi.data.backup.restore

/**
 * How far a restore reaches when this device syncs (D046, D046a). On a device that doesn't sync both only run the
 * restore.
 */
interface SyncedRestore {
    /**
     * Runs [restore] so that what it writes counts as changed at [backupCreatedAt] (epoch milliseconds): an edit made
     * on any device after the backup survives, and the backup fills in only what is older or missing. What was removed
     * after the backup stays removed, unless [bringBackRemoved] has it come back on every device.
     *
     * Returns how many of the backup's titles stay out of the Library for having been removed.
     */
    suspend fun onThisDevice(backupCreatedAt: Long, bringBackRemoved: Boolean, restore: suspend () -> Unit): Int

    /**
     * Empties what [scope] names and runs [restore], both as changes made now, so every device of the account returns
     * to the backup there. When [restore] fails or is cancelled, everything is put back as it was and no device hears
     * of it.
     */
    suspend fun <T> rollingBackAccount(scope: RollbackScope, restore: suspend () -> T): T
}

/**
 * What a rollback gives up for the backup's copy: in the profiles [profileUuids], of which this device may not have
 * every one, only the kinds of data the backup holds any of. A person can leave any of them out of a backup, which
 * doesn't say so, and emptying one the backup can't fill again would lose it on every device.
 */
data class RollbackScope(
    val profileUuids: Set<String>,
    val library: Boolean,
    val chapters: Boolean,
    val history: Boolean,
    val categories: Boolean,
)
