package tachiyomi.domain.library.service

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.update.model.LibraryUpdateResult
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.domain.library.update.model.LibraryUpdateState

/**
 * Every library update, of every profile, waits its turn in one queue, so profiles never update at the same time and
 * opening another profile leaves a started update in place. A profile has at most one update running or waiting.
 */
interface LibraryUpdateQueue {
    /** False where the platform cannot run library updates, so screens can hide what would start one. */
    val isOffered: Boolean

    /** Checks what the update rules allow, limited to one page of the library when a scope is given. */
    suspend fun startNow(
        category: Category? = null,
        sourceId: Long? = null,
        entryType: EntryType? = null,
    ): LibraryUpdateStart

    /** Checks the picked entries whatever the rules say, leaving out only entries set to Never. */
    suspend fun startSelection(entryIds: Collection<Long>): LibraryUpdateStart

    suspend fun startSkippedOfLatest(): LibraryUpdateStart

    /** Queues the automatic update of [profileId], unless that profile already has an update running or waiting. */
    suspend fun startAutomatic(profileId: Long)

    /**
     * Queues a check of [profileId]'s library series with a chapter scheduled at its source that opened since they were
     * last checked, unless none did or that profile already has an update running or waiting.
     */
    suspend fun startUnlockCheck(profileId: Long)

    /** Stops the update of the active profile, running or waiting; the next one in the queue goes ahead. */
    suspend fun stop()

    /** Stops the update of [profileId], running or waiting; the next one in the queue goes ahead. */
    suspend fun stop(profileId: Long)

    /**
     * The update of [profileId], or null when it has none. A running update shows up once it has decided to go ahead,
     * and a waiting one only while another profile's update runs.
     */
    fun stateFlow(profileId: Long): Flow<LibraryUpdateState?>

    /**
     * Waits until the update [updateId] of the active profile has ended, on its own or stopped, and tells what it did.
     * It waits on while another profile is active, and for an update that was taken out of the queue before its turn.
     */
    suspend fun awaitResult(updateId: String): LibraryUpdateResult
}
