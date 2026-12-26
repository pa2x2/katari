package app.katari.sync.client.localsource.row

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.setting.read.SettingReads
import dev.zacsweers.metro.Inject
import tachiyomi.data.DatabaseHandler

/**
 * Keeps the rows of local titles in step with the account. Unlike a source's, they come and go with the folders here:
 * records of a chapter can arrive long before its file does, so each entry that got rows ([LocalRowTriggers]) takes in
 * what other devices recorded of it, and its folder is compared with the server soon.
 */
@Inject
class LocalTitleRows(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val connection: SyncConnection,
    private val preferences: SyncPreferences,
    private val settings: SettingReads,
) {
    /** Brings in step what was noted so far, before a sync run asks the server for anything newer. */
    suspend fun settle() {
        agree()
        if (!preferences.choices().syncs(DataGroup.LOCAL_SOURCE)) {
            handler.await { sync_local_sourceQueries.clearTouched() }
            return
        }
        val device = connection.state().device ?: return
        do {
            val touched = handler.awaitList { sync_local_sourceQueries.touched(BATCH) }
            if (touched.isEmpty()) return
            writing.write { session ->
                val reads = LocalReads(this, device, settings)
                sync_local_sourceQueries.touched(BATCH).awaitAsList().forEach { entryId ->
                    session.localTitle(entryId)?.let { title ->
                        sync_local_sourceQueries.checkAt(title.type, title.folder, 0)
                        reads.entryKey(entryId)?.let { session.takeIn(it) }
                    }
                    // Last, as what was taken in notes the entry again
                    sync_local_sourceQueries.untouch(entryId)
                }
            }
        } while (true)
    }

    /** Notes the files here that the account now has as well, as it gave them or once it took them. */
    suspend fun agree() {
        handler.await { sync_local_sourceQueries.agreeOnCopies() }
    }

    private companion object {
        // Few enough that nothing else waits long for the database
        const val BATCH = 20L
    }
}
