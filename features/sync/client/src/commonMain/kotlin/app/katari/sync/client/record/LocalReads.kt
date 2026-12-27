package app.katari.sync.client.record

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.kind.localtitle.LOCAL_SOURCE_REFERENCE
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.client.setting.read.SettingReads
import app.katari.sync.data.EntryRow
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.library.LibraryRecords
import app.katari.sync.records.localtitle.LocalTitleId
import tachiyomi.data.Database

/**
 * Reads of local rows and preferences within one transaction, such as a drain's, with the keys of the records rows
 * refer to. Entry rows and the keys found or assigned here are remembered while it lasts, so a category given a random
 * key keeps it when its memberships refer to it: nothing may change what an entry's or chapter's key is computed from
 * while an instance is in use.
 */
class LocalReads internal constructor(
    val database: Database,
    /** This device, whose own share of running totals a record holds apart from other devices' shares. */
    val device: DeviceId,
    val settings: SettingReads,
) {
    private val entries = HashMap<Long, EntryRow?>()

    // Keys are hashes, which each of an entry's chapters, and each record of a chapter, would otherwise read and compute
    // again: a first sync spent a sixth of its recording on them
    private val entryKeys = HashMap<Long, String?>()
    private val chapterKeys = HashMap<Long, String?>()
    private val profileUuids = HashMap<Long, String?>()
    private val randomKeys = HashMap<Pair<String, LocalRef>, String>()

    suspend fun entry(entryId: Long): EntryRow? = entries.getOrPut(entryId) {
        database.sync_local_rowsQueries.entryRow(entryId).awaitAsOneOrNull()
    }

    /** The titles merged entry [rootEntryId]'s source listed last, in its order. */
    suspend fun sourceListing(profileId: Long, rootEntryId: Long): List<Long> =
        database.sync_local_rowsQueries.sourceListing(profileId, rootEntryId).awaitAsList()

    /** The key of the entry, or null when it is gone. */
    suspend fun entryKey(entryId: Long): String? = entryKeys.getOrPut(entryId) { entry(entryId)?.let(::entryKeyOf) }

    /**
     * [entryKey] for a record that names the entry beside something else, as a merge names each title in it: null for
     * one of the local source as well, which has no row on a device without its files.
     */
    suspend fun keyOnEveryDevice(entryId: Long): String? = entryKey(entryId)?.takeUnless { isLocal(entryId) }

    /** Whether the entry is of the local source. */
    suspend fun isLocal(entryId: Long): Boolean = entry(entryId)?.isLocal == true

    fun entryKeyOf(entry: EntryRow): String = entryKey(
        profileUuid = entry.profile_uuid,
        source = SourceReference(entry.id_scheme, entry.external_id),
        url = entry.url,
        type = entry.type,
    )

    suspend fun chapterKey(chapterId: Long): String? = chapterKeys.getOrPut(chapterId) {
        val chapter = database.sync_local_rowsQueries.chapterRow(chapterId).awaitAsOneOrNull()
        chapter?.let { entryKey(it.entry_id)?.let { entryKey -> chapterKey(entryKey, it.url) } }
    }

    fun chapterKey(entryKey: String, url: String): String = RecordKeys.derive(CHAPTER, entryKey, url)

    suspend fun profileUuid(profileId: Long): String? = profileUuids.getOrPut(profileId) {
        database.sync_local_rowsQueries.profileUuid(profileId).awaitAsOneOrNull()
    }

    /**
     * The key of a category. The Default category is one row (`_id = 0`) every profile shares and nobody edits, so
     * it is not a record: each profile's Default has a key computed from the profile, which is the same on every
     * device, for the records that refer to it. Other categories were made by a person and have random keys.
     */
    suspend fun categoryKey(categoryId: Long, profileId: Long): String? {
        if (categoryId == DEFAULT_CATEGORY_ID) {
            return RecordKeys.derive(DEFAULT_CATEGORY, profileUuid(profileId) ?: return null)
        }
        return randomKey(LibraryRecords.CATEGORY.name, LocalRef.of(categoryId))
    }

    /** The key a record of [kind] made by a person has: the one it was stored with, or a new random one. */
    suspend fun randomKey(kind: String, ref: LocalRef): String = randomKeys.getOrPut(kind to ref) {
        database.sync_recordsQueries.getByLocalRef(kind, ref.json).awaitAsOneOrNull()?.record_key
            ?: RecordKeys.random()
    }

    companion object {
        const val ENTRY = "entry"
        const val CHAPTER = "chapter"
        const val DEFAULT_CATEGORY = "category.default"
        private const val DEFAULT_CATEGORY_ID = 0L

        fun entryKey(profileUuid: String, source: SourceReference, url: String, type: String): String =
            RecordKeys.derive(ENTRY, profileUuid, source.idScheme, source.externalId.toString(), url, type)

        /** The key of the entry of the local source's [title] in a profile. */
        fun entryKey(profileUuid: String, title: LocalTitleId): String =
            entryKey(profileUuid, LOCAL_SOURCE_REFERENCE, title.folder, title.type)
    }
}

/** Whether the entry is of the local source. */
internal val EntryRow.isLocal: Boolean get() = id_scheme == LOCAL_SOURCE_REFERENCE.idScheme
