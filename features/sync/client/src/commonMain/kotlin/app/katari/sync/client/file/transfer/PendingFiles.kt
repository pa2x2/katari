package app.katari.sync.client.file.transfer

import app.katari.sync.client.file.local.dataGroup
import app.katari.sync.client.file.local.stored
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.protocol.file.FileCategory
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import tachiyomi.data.DatabaseHandler

/** How many custom covers and fonts wait to move, as they change; of local titles, only the files that can't. */
@Inject
class PendingFiles(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val localTitles: LocalSendingProgress,
) {
    /** Files this device holds that the server may lack, not counting [refusedAsTooLarge] and [waitingForRoom]. */
    fun uploads(): Flow<Long> = handler.subscribeToOne { sync_filesQueries.uploadCount() }

    /** Files this device holds that don't fit in what the account can store on the server. */
    fun waitingForRoom(): Flow<Long> = combine(
        handler.subscribeToOne { sync_filesQueries.waitingForRoomCount() },
        localTitles.held(),
    ) { files, held -> files + held.values.sumOf { it.withoutRoom } }

    fun refusedAsTooLarge(): Flow<Long> = combine(
        handler.subscribeToOne { sync_filesQueries.refusedCount() },
        localTitles.held(),
    ) { files, held -> files + held.values.sumOf { it.tooLarge } }

    /**
     * Files records name that aren't here yet, not counting [missingOnServer], nor files of a kind this device doesn't
     * sync, which it never fetches.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun downloads(): Flow<Long> = preferences.dataOff.changes().flatMapLatest {
        val choices = preferences.choices()
        val categories = FileCategory.entries.filter { choices.syncs(it.dataGroup) }.map { it.stored }
        handler.subscribeToOne { sync_filesQueries.downloadCount(categories) }
    }

    fun missingOnServer(): Flow<Long> = handler.subscribeToOne { sync_filesQueries.unavailableCount() }
}
