package app.katari.sync.client.apply

import app.katari.sync.client.kind.replacement.carry.MigrationCarryRules
import app.katari.sync.client.kind.replacement.carry.ReplacedEntryEdits
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.setting.apply.SettingWrites
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.library.ProfilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import tachiyomi.data.Database

/**
 * What a kind writes an incoming record with, inside the transaction that applies it: the database, the preference
 * stores, and the local IDs of the records the record refers to.
 *
 * A record refers to others by key. Its parent's local ID comes from the record this device stores for the parent;
 * when that record is here but its row is not, such as an entry whose row was removed as cache, the row is written
 * from the stored record first. A parent with no record here leaves the record waiting for it.
 */
internal interface LocalWrites {
    val database: Database
    val settings: SettingWrites
    val migrationRules: MigrationCarryRules

    /** What was edited on entries that others replaced, which goes to those. */
    val replacedEntries: ReplacedEntryEdits

    /** This device, as its account knows it. */
    val device: DeviceId

    /** The profile open on this device, which sync never deletes from under the person. */
    val activeProfileId: Long

    /**
     * Whether what is applied just came from other devices of an account this one was in step with, so that a deletion
     * may take files from the person's folders. It may not in a first sync, or as a part is synced again after it was off.
     */
    val isArriving: Boolean

    suspend fun profileId(uuid: String): Resolved

    suspend fun entryId(entryKey: String): Resolved

    suspend fun chapterId(chapterKey: String): Resolved

    /** The category [categoryKey] of a profile, the Default one (0) included, following categories merged by name. */
    suspend fun categoryId(categoryKey: String, profileUuid: String): Resolved

    /** [Resolved.Found] with 0 when the session's row is here, since sessions are named by their own ID. */
    suspend fun activitySession(sessionId: String): Resolved

    /** This device's key for [source], registering it when no extension here has provided it yet. */
    suspend fun sourceKey(source: SourceReference): Long

    /**
     * A timestamp for a change sync makes on this device's behalf, such as merging two categories into one: after
     * every edit this device has made or seen, as a person's edit made now would be.
     */
    suspend fun newEdit(): HybridTimestamp

    /**
     * Merges [payload] into the record [key] as a change of this device's, pushed like a person's edit, and writes the
     * result to the rows. Nothing changes when the record already holds every edit in [payload].
     */
    suspend fun <P : Any> change(kind: SyncedKind<P>, key: String, payload: P)

    /** Deletes the record [key] and what it stands for here as a person's deletion does, unless it is deleted already. */
    suspend fun <P : Any> delete(kind: SyncedKind<P>, key: String)

    /**
     * Writes what the account holds of the entry [entryKey] of the local source to its rows, which may have been made
     * after those records came. Nothing is written while the entry has no row and gets none
     * ([app.katari.sync.client.kind.entry.EntryKind]).
     */
    suspend fun takeIn(entryKey: String)

    /** Writes the profile [payload] as a new row. */
    suspend fun insertProfile(payload: ProfilePayload)

    /** Deletes the profile [profileId] from this device, its files and settings once the transaction has committed. */
    suspend fun deleteProfile(profileId: Long)

    /** The title of the local source the entry is; null for an entry of any other source. */
    suspend fun localTitle(entryId: Long): LocalTitleId?

    /**
     * Notes that another device changed [title], for the app to take in ([app.katari.sync.client.localsource.news.LocalTitleNews]);
     * [newFile] is where the file lies that it added, null for any other change.
     */
    suspend fun localTitleChanged(title: LocalTitleId, newFile: String? = null)

    /** Writes the record [key] to the rows again as this device stores it, such as after its profile came back. */
    suspend fun reapply(key: String)

    /** [reapply] for every live record of the profile [uuid], those that others refer to first. */
    suspend fun reapplyProfile(uuid: String)

    /** The last edit of anything in the profile [uuid], the profile's own record aside; null when it holds nothing. */
    suspend fun newestEditIn(uuid: String): HybridTimestamp?

    /** The profile the record of [kind] holding [payload] is in, by its entry when it names none; null when in none. */
    suspend fun <P : Any> profileOf(kind: SyncedKind<P>, payload: P): String?

    /**
     * Runs [action] once the records written together with this one are, once for each [id] however many of them
     * ask, for work decided from many records at once. Its failure is the failure of the record [cause], the first
     * that asked.
     */
    fun afterRecords(id: String, cause: String, action: suspend () -> Unit)

    /**
     * Notes that the chapter [chapterId] of [entryId], unread here before, is read now: [marked] when the person marked
     * it read, rather than reading it.
     */
    fun chapterRead(entryId: Long, chapterId: Long, marked: Boolean)

    /**
     * Notes that the setting [key], in [profileId]'s store or the shared one when null, is about to be written as
     * [value], edited [at] on the device it names, so that a change from another device can be listed and this
     * device's value put back ([app.katari.sync.client.arrival.SettingArrivals]).
     */
    suspend fun settingArriving(profileId: Long?, key: String, value: Any?, at: HybridTimestamp)
}
