package app.katari.sync.server.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.devicechoice.DeviceChoicesRecords
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.storage.ServerStorage

/**
 * The titles of accounts' local sources, put together from the records the devices sync and changed through them, so
 * devices take a change of the page as they do one another's. A record in a version only newer apps write is left out.
 */
class LocalTitles(private val storage: ServerStorage, private val edits: RecordEdits) {
    /** The titles of the account by name. */
    fun list(accountId: Long): List<StoredLocalTitle> = storage.read {
        val titles = payloads(accountId, LocalTitleRecords.TITLE).associateBy { LocalTitleId(it.type, it.folder) }
        val files = payloads(accountId, LocalTitleRecords.FILE).groupBy { LocalTitleId(it.type, it.folder) }
        val holdings = payloads(accountId, LocalTitleRecords.HOLDING).groupBy { LocalTitleId(it.type, it.folder) }
        (titles.keys + files.keys).mapNotNull { id ->
            StoredLocalTitle(
                key = LocalTitleRecords.titleKey(id),
                id = id,
                type = id.entryType ?: return@mapNotNull null,
                record = titles[id],
                files = files[id].orEmpty(),
                holdings = holdings[id].orEmpty().associate { it.device to it.held.value },
            )
        }
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, StoredLocalTitle::name))

    /** The title [key] names; null when the account has none. */
    fun find(accountId: Long, key: String): StoredLocalTitle? = list(accountId).find { it.key == key }

    /** A title of the account that a device would keep in the folder of [id]; storage often takes no two so alike. */
    internal fun sharingFolder(accountId: Long, id: LocalTitleId): StoredLocalTitle? =
        list(accountId).find { it.id.type == id.type && it.id.folder.equals(id.folder, ignoreCase = true) }

    /** The devices that take the account's local titles; what others said they have isn't theirs to lose. */
    fun devicesTakingPart(accountId: Long): Set<DeviceId> = storage.read {
        payloads(accountId, DeviceChoicesRecords.FORMAT)
            .filter { it.choices.value.syncsLocalSource }
            .mapTo(HashSet()) { it.device }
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
            delete(LocalTitleRecords.TITLE, title.key) { it.copy(deletesOwnFiles = ownFilesToo) }
        }
        return found
    }

    private fun <P : Any> payloads(accountId: Long, format: RecordFormat<P>): List<P> =
        storage.records.live(accountId, format.name)
            .filter { format.reads(it.kindVersion) }
            .map { format.decode(it.payload) }
}
