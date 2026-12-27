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
            isOfNewerApp = records.any { record ->
                CHANGED_FORMATS.any { it.name == record.kind && !it.reads(record.kindVersion) }
            },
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
     * devices delete the files people put there as well.
     */
    fun delete(accountId: Long, key: String, ownFilesToo: Boolean): DeletionOutcome {
        var outcome = DeletionOutcome.NO_TITLE
        var files = emptyList<String>()
        edits.edit(accountId) {
            val title = find(accountId, key) ?: return@edit
            if (title.isOfNewerApp) {
                outcome = DeletionOutcome.MADE_BY_NEWER_APP
                return@edit
            }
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
            files = title.files.map { LocalTitleRecords.fileKey(title.id, it.path) }
            outcome = DeletionOutcome.DELETED
        }
        // After what decides it all, and not all at once: what devices send meanwhile would wait for it
        deleteFiles(accountId, files)
        return outcome
    }

    /**
     * Deletes what is left of the titles whose deletion on the page the server was stopped in. A device deletes each
     * file it knows of itself, so one that outlives the title there is one it never saw, which stays.
     */
    fun finishDeletions() = storage.accounts.ids().forEach(::finishDeletions)

    private fun finishDeletions(accountId: Long) {
        val withoutTitle = storage.read {
            storage.records.groupsOf(accountId, LocalTitleRecords.FILE.name) -
                storage.records.groupsOf(accountId, LocalTitleRecords.TITLE.name)
        }
        withoutTitle.forEach { key ->
            val left = storage.read {
                val title = storage.records.copiesOf(accountId, listOf(key))
                    .firstOrNull { it.record.deleted && edits.isMadeOnPage(it.record) }
                    ?: return@read emptyList()
                val files = storage.records.liveInGroup(accountId, key).payloads(LocalTitleRecords.FILE).keys
                // A file that came after the title went is there because a device sends the title again
                storage.records.copiesOf(accountId, files).filter { it.sequence < title.sequence }.map { it.record.key }
            }
            deleteFiles(accountId, left)
        }
    }

    private fun deleteFiles(accountId: Long, keys: List<String>) = keys.chunked(FILES_DELETED_AT_ONCE).forEach { some ->
        edits.edit(accountId) { some.forEach { delete(LocalTitleRecords.FILE, it) } }
    }

    private companion object {
        const val FILES_DELETED_AT_ONCE = 500

        /** Of the records that make up a title for every device. */
        val CHANGED_FORMATS = listOf(LocalTitleRecords.TITLE, LocalTitleRecords.FILE)
    }
}

enum class DeletionOutcome { DELETED, NO_TITLE, MADE_BY_NEWER_APP }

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
