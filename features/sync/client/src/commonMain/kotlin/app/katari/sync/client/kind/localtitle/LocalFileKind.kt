package app.katari.sync.client.kind.localtitle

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
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import kotlin.time.Clock

/**
 * The files of the account's local titles, keyed by title and path, changed as [LocalTitleKind] is and known in
 * `sync_local_source_files`. A record is there before its file is on the server, naming the device that sends it, so
 * the others show the chapter meanwhile; the envelope lists the file only once the server has it.
 */
object LocalFileKind : SyncedKind<LocalFilePayload>(LocalTitleRecords.FILE, Absence.TOMBSTONE) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<LocalFilePayload> = LocalRead.NotSynced

    /**
     * Where two devices added a file at the same path before either saw the other's, the first the server took stays:
     * the other device then sees its own is a separate one, and keeps it.
     */
    override fun merge(local: LocalFilePayload, incoming: LocalFilePayload): LocalFilePayload {
        val neitherWasEdited = local.content.at == Stamped.UNKNOWN_EDIT && incoming.content.at == Stamped.UNKNOWN_EDIT
        return local.copy(content = if (neitherWasEdited) incoming.content else latest(local.content, incoming.content))
    }

    /** The content of the file as [state] has it, or had it before it was deleted. */
    internal fun lastContent(state: RecordState): Stamped<LocalFileContent>? {
        val bytes = when (state) {
            is RecordState.Live -> state.bytes
            is RecordState.Deleted -> state.tombstone.last.takeIf { it.isNotEmpty() } ?: return null
        }
        return decode(bytes).content
    }

    override val files: (LocalFilePayload) -> List<FileReference> = LocalTitleRecords::filesOf

    override suspend fun apply(writes: LocalWrites, key: String, payload: LocalFilePayload): ApplyOutcome {
        val title = LocalTitleId(payload.type, payload.folder)
        if (!title.canHold(payload.path)) return ApplyOutcome.Applied(null)
        val content = payload.content.value
        val queries = writes.database.sync_local_sourceQueries
        val before = queries.file(title.type, title.folder, payload.path).awaitAsOneOrNull()
        // That its device has sent it by now changes nothing about the title
        val isUnchanged = before != null && before.sha256 == content.file.sha256 &&
            before.inside == content.inside && before.text == content.text
        queries.upsertFile(
            recordKey = key,
            type = payload.type,
            folder = payload.folder,
            path = payload.path,
            sha256 = content.file.sha256,
            size = content.file.size,
            modifiedAt = content.modifiedAt,
            isPictureFolder = content.isPictureFolder,
            inside = content.inside,
            text = content.text,
            sender = content.sender?.value,
            heardAt = Clock.System.now().toEpochMilliseconds(),
        )
        queries.keepAfterAll(title.type, title.folder, payload.path)
        if (before == null) {
            queries.disagreeOnOwn(title.type, title.folder, payload.path, content.file.sha256)
            // Also as this device takes in all the account has at first: chapters of the person's may be here already
            if (content.sender != writes.device) queries.markNew(title.type, title.folder, payload.path)
        }
        if (!isUnchanged) {
            writes.takeInEntriesOf(title, cause = key)
            writes.localTitleChanged(title, newFile = payload.path.takeIf { before == null })
        }
        return ApplyOutcome.Applied(null)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        val queries = writes.database.sync_local_sourceQueries
        queries.fileOf(key).awaitAsOneOrNull()?.let { file ->
            if (writes.isArriving) queries.letDownloadGo(file.type, file.folder, file.path)
            queries.ownWhatStays(file.type, file.folder, file.path)
            writes.localTitleChanged(LocalTitleId(file.type, file.folder))
        }
        queries.deleteFile(key)
        return ApplyOutcome.Applied(null)
    }
}
