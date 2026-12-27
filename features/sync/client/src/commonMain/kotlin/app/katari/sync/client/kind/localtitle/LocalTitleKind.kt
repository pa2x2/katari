package app.katari.sync.client.kind.localtitle

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitlePayload
import app.katari.sync.records.localtitle.LocalTitleRecords

/**
 * The titles of local sources the account keeps, keyed by type and folder. No row of the app's holds one: a device
 * compares its folders with them ([app.katari.sync.client.localsource.check.LocalTitleCheck]) and changes them itself,
 * and what every device knows of them is in `sync_local_source_titles`.
 */
object LocalTitleKind : SyncedKind<LocalTitlePayload>(LocalTitleRecords.TITLE, Absence.TOMBSTONE) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<LocalTitlePayload> = LocalRead.NotSynced

    override fun merge(local: LocalTitlePayload, incoming: LocalTitlePayload) = local.copy(
        cover = latest(local.cover, incoming.cover),
        inside = latest(local.inside, incoming.inside),
        deletesOwnFilesOn = (local.deletesOwnFilesOn + incoming.deletesOwnFilesOn).distinct().sortedBy { it.value },
    )

    override val files: (LocalTitlePayload) -> List<FileReference> = LocalTitleRecords::filesOf

    override suspend fun apply(writes: LocalWrites, key: String, payload: LocalTitlePayload): ApplyOutcome {
        val title = LocalTitleId(payload.type, payload.folder)
        if (!title.canHold()) return ApplyOutcome.Applied(null)
        val cover = payload.cover.value
        val queries = writes.database.sync_local_sourceQueries
        val before = queries.title(title.type, title.folder).awaitAsOneOrNull()
        queries.upsertTitle(
            recordKey = key,
            type = payload.type,
            folder = payload.folder,
            coverSha256 = cover?.sha256,
            coverSize = cover?.size ?: 0,
            inside = payload.inside.value,
        )
        writes.takeInEntriesOf(title, cause = key)
        if (before?.cover_sha256 != cover?.sha256 || before?.inside != payload.inside.value) {
            writes.localTitleChanged(title)
        }
        return ApplyOutcome.Applied(null)
    }

    /** What stays here of the title isn't sent again by itself. */
    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        val queries = writes.database.sync_local_sourceQueries
        queries.titleOf(key).awaitAsOneOrNull()?.let { title ->
            if (writes.isArriving &&
                writes.device in writes.deletingOwnFiles(key)
            ) {
                queries.letOwnGo(title.type, title.folder)
            }
            queries.keepOnServer(title.type, title.folder, onServer = false)
            // A file this device was about to send would bring the title back, and never come
            queries.files(title.type, title.folder).awaitAsList()
                .filter { it.sender == writes.device.value }
                .forEach { writes.delete(LocalFileKind, it.record_key) }
            // Whoever deleted it, the app looks what is left
            queries.noteNews(title.type, title.folder, path = "", isNew = false)
        }
        queries.deleteTitle(key)
        return ApplyOutcome.Applied(null)
    }

    private suspend fun LocalWrites.deletingOwnFiles(key: String): List<DeviceId> {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        val state = stored?.let { RecordState.of(it.deleted, it.payload) } as? RecordState.Deleted
        return state?.tombstone?.last?.takeIf { it.isNotEmpty() }?.let(::decode)?.deletesOwnFilesOn.orEmpty()
    }
}

/**
 * Writes what other devices recorded of the entries of [title] to the rows here once the records written together are,
 * as its entries and chapters have rows only where the account or this device has the files.
 */
internal fun LocalWrites.takeInEntriesOf(title: LocalTitleId, cause: String) {
    afterRecords("local title ${title.type}/${title.folder}", cause) {
        database.sync_local_rowsQueries.profiles().awaitAsList().forEach { profile ->
            takeIn(LocalReads.entryKey(profile.uuid, title))
        }
    }
}
