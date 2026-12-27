package app.katari.sync.server.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.devicechoice.DeviceChoicesRecords
import app.katari.sync.records.devicechoice.PublishedChoices
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.record.payloads
import app.katari.sync.server.storage.ServerStorage
import java.text.Normalizer

/**
 * The titles of accounts' local sources, put together from the records the devices sync and changed through them, so
 * devices take a change of the page as they do one another's.
 */
class LocalTitles(private val storage: ServerStorage, private val edits: RecordEdits) {
    /**
     * The titles of the account by name. The files of each are read only for as long as it takes to tell what lists
     * show: those of a large account wouldn't fit in a small server's memory all at once.
     */
    fun list(accountId: Long): List<ListedLocalTitle> = storage.read {
        val keys = storage.records.groupsOf(accountId, LocalTitleRecords.TITLE.name) +
            storage.records.groupsOf(accountId, LocalTitleRecords.FILE.name)
        keys.mapNotNull { find(accountId, it)?.listed }
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, ListedLocalTitle::name))

    /** The title [key] names; null when the account has none. */
    fun find(accountId: Long, key: String): StoredLocalTitle? {
        val records = storage.records.liveInGroup(accountId, key)
        val title = records.payloads(LocalTitleRecords.TITLE).values.firstOrNull()
        val files = records.payloads(LocalTitleRecords.FILE).values
        val id = title?.let { LocalTitleId(it.type, it.folder) }
            ?: files.firstOrNull()?.let { LocalTitleId(it.type, it.folder) }
            ?: return null
        return StoredLocalTitle(
            key = key,
            id = id,
            type = id.entryType ?: return null,
            record = title,
            files = files.toList(),
            holdings = records.payloads(LocalTitleRecords.HOLDING).values.associate { it.device to it.held.value },
            requests = records.payloads(LocalTitleRecords.LIBRARY_REQUEST).values
                .associate { it.device to it.request.value },
        )
    }

    /** The folders the account's titles are in on every device. */
    internal fun folders(accountId: Long): TitleFolders {
        val titles = storage.read { storage.payloads(accountId, LocalTitleRecords.TITLE) }
        return TitleFolders(
            keys = titles.entries.associate { (key, title) -> LocalTitleId(title.type, title.folder) to key },
            find = { find(accountId, it) },
        )
    }

    /** What each device chose to sync; one that never said is left out. */
    internal fun deviceChoices(accountId: Long): Map<DeviceId, PublishedChoices> = storage.read {
        storage.payloads(accountId, DeviceChoicesRecords.FORMAT).values.associate { it.device to it.choices.value }
    }

    /**
     * Deletes the title [key] names from the server, and with that what devices downloaded of it. With [ownFilesToo],
     * devices delete the files people put there as well. False when the account has no such title.
     */
    fun delete(accountId: Long, key: String, ownFilesToo: Boolean): Boolean {
        val title = find(accountId, key) ?: return false
        edits.edit(accountId) {
            val devices = title.holdings.filterValues { ownFilesToo && it.own.count > 0 }.keys
            delete(LocalTitleRecords.TITLE, title.key) {
                it.copy(deletesOwnFilesOn = devices.sortedBy(DeviceId::value))
            }
            title.holdings.keys.forEach { device ->
                delete(LocalTitleRecords.HOLDING, LocalTitleRecords.holdingKey(title.id, device))
            }
            title.requests.keys.forEach { device ->
                delete(LocalTitleRecords.LIBRARY_REQUEST, LocalTitleRecords.libraryRequestKey(title.id, device))
            }
        }
        // After what decides it all, and not all at once: what devices send meanwhile would wait for it
        title.files.chunked(FILES_DELETED_AT_ONCE).forEach { files ->
            edits.edit(accountId) {
                files.forEach { delete(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(title.id, it.path)) }
            }
        }
        return true
    }

    private companion object {
        const val FILES_DELETED_AT_ONCE = 500
    }
}

/** The titles of an account by their folders, [find] loading the one a key of [keys] names. */
internal class TitleFolders(keys: Map<LocalTitleId, String>, private val find: (key: String) -> StoredLocalTitle?) {
    private val keys = keys.mapKeys { (id, _) -> id.withComparableName() }

    /** The title that a device would keep in the folder of [id]; storage often takes no two so alike. */
    fun sharing(id: LocalTitleId): StoredLocalTitle? =
        find(keys[id.withComparableName()] ?: LocalTitleRecords.titleKey(id))

    /** Without what looks the same in two names: their case, and how an accent is written. */
    private fun LocalTitleId.withComparableName() =
        copy(folder = Normalizer.normalize(folder, Normalizer.Form.NFC).lowercase())
}
