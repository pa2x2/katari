package app.katari.sync.client.kind.localtitle

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.identity.RecordKeys
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference

/**
 * The titles of local sources the account keeps, keyed by type and folder. No row of the app's holds one: a device
 * compares its folders with them ([app.katari.sync.client.localsource.check.LocalTitleCheck]) and changes them itself,
 * and what every device knows of them is in `sync_local_source_titles`.
 */
object LocalTitleKind : SyncedKind<LocalTitlePayload>(
    "local.title",
    1,
    LocalTitlePayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    fun key(title: LocalTitleId): String = RecordKeys.derive(name, title.type, title.folder)

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<LocalTitlePayload> = LocalRead.NotSynced

    override fun merge(local: LocalTitlePayload, incoming: LocalTitlePayload) = local.copy(
        cover = latest(local.cover, incoming.cover),
        inside = latest(local.inside, incoming.inside),
    )

    override val files: (LocalTitlePayload) -> List<FileReference> = { payload ->
        listOfNotNull(payload.cover.value?.reference(FileCategory.LOCAL_TITLE))
    }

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

    /** A device whose own files the title is made of keeps them, and doesn't send them again by itself. */
    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        val queries = writes.database.sync_local_sourceQueries
        queries.titleOf(key).awaitAsOneOrNull()?.let { title ->
            if (queries.copies(title.type, title.folder).awaitAsList().isNotEmpty()) {
                queries.keepOnServer(title.type, title.folder, onServer = false)
            }
        }
        queries.deleteTitle(key)
        return ApplyOutcome.Applied(null)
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
