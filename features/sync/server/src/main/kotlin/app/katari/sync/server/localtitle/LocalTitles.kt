package app.katari.sync.server.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.devicechoice.DeviceChoicesRecords
import app.katari.sync.records.devicechoice.PublishedChoices
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.record.payloads
import app.katari.sync.server.storage.ServerStorage

/**
 * The titles of accounts' local sources, put together from the records the devices sync and changed through them, so
 * devices take a change of the page as they do one another's.
 */
class LocalTitles(private val storage: ServerStorage, private val edits: RecordEdits) {
    /** The titles of the account by name. */
    fun list(accountId: Long): List<StoredLocalTitle> = storage.read {
        val titles = storage.payloads(accountId, LocalTitleRecords.TITLE).values.associateBy {
            LocalTitleId(it.type, it.folder)
        }
        val files = storage.payloads(accountId, LocalTitleRecords.FILE).values.groupBy {
            LocalTitleId(it.type, it.folder)
        }
        val holdings = storage.payloads(accountId, LocalTitleRecords.HOLDING).values
            .groupBy { LocalTitleId(it.type, it.folder) }
        val requests = storage.payloads(accountId, LocalTitleRecords.LIBRARY_REQUEST).values
            .groupBy { LocalTitleId(it.type, it.folder) }
        (titles.keys + files.keys).mapNotNull { id ->
            StoredLocalTitle(
                key = LocalTitleRecords.titleKey(id),
                id = id,
                type = id.entryType ?: return@mapNotNull null,
                record = titles[id],
                files = files[id].orEmpty(),
                holdings = holdings[id].orEmpty().associate { it.device to it.held.value },
                requests = requests[id].orEmpty().associate { it.device to it.request.value },
            )
        }
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, StoredLocalTitle::name))

    /** The title [key] names; null when the account has none. */
    fun find(accountId: Long, key: String): StoredLocalTitle? = list(accountId).find { it.key == key }

    /** The account's title [sharingFolder] finds. */
    internal fun sharingFolder(accountId: Long, id: LocalTitleId): StoredLocalTitle? =
        list(accountId).sharingFolder(id)

    /** What each device chose to sync; one that never said is left out. */
    internal fun deviceChoices(accountId: Long): Map<DeviceId, PublishedChoices> = storage.read {
        storage.payloads(accountId, DeviceChoicesRecords.FORMAT).values.associate { it.device to it.choices.value }
    }

    /**
     * Deletes the title [key] names from the server, and with that what devices downloaded of it. With [ownFilesToo],
     * devices delete the files people put there as well. False when the account has no such title.
     */
    fun delete(accountId: Long, key: String, ownFilesToo: Boolean): Boolean {
        var found = false
        edits.edit(accountId) {
            val title = find(accountId, key) ?: return@edit
            found = true
            title.files.forEach { delete(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(title.id, it.path)) }
            title.holdings.keys.forEach { device ->
                delete(LocalTitleRecords.HOLDING, LocalTitleRecords.holdingKey(title.id, device))
            }
            title.requests.keys.forEach { device ->
                delete(LocalTitleRecords.LIBRARY_REQUEST, LocalTitleRecords.libraryRequestKey(title.id, device))
            }
            delete(LocalTitleRecords.TITLE, title.key) { it.copy(deletesOwnFiles = ownFilesToo) }
        }
        return found
    }
}

/** The title that a device would keep in the folder of [id]; storage often takes no two so alike. */
internal fun List<StoredLocalTitle>.sharingFolder(id: LocalTitleId): StoredLocalTitle? =
    find { it.id.type == id.type && it.id.folder.equals(id.folder, ignoreCase = true) }
