package app.katari.sync.client.kind.profile

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Deletes a profile on this device with everything it owns, exactly as the person deleting it here does, files
 * included. The app provides it; sync calls it inside its own transaction, so the profile's rows go with the records
 * that deleted it and none of the deletion is captured as an edit of this device's.
 */
interface LocalProfileDeletion {
    /**
     * Deletes the profile's rows, and returns what deletes its files and settings. That is run once the transaction has
     * committed, since a rollback brings back only rows.
     */
    suspend fun deleteRows(profileId: Long): suspend () -> Unit
}

/** Runs what [LocalProfileDeletion.deleteRows] returned, once the transaction those rows went in has committed. */
internal suspend fun removeDeletedProfiles(removals: Collection<suspend () -> Unit>) = withContext(NonCancellable) {
    removals.forEach { remove ->
        try {
            remove()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Removing the files and settings of a deleted profile failed" }
        }
    }
}
