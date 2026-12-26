package app.katari.sync.client.kind.localtitle

import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.identity.RecordKeys
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.payload.Stamped
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference

/**
 * The files of the account's local titles, keyed by title and path, changed as [LocalTitleKind] is and known in
 * `sync_local_source_files`. A record is there before its file is on the server, naming the device that sends it, so
 * the others show the chapter meanwhile; the envelope lists the file only once the server has it.
 */
object LocalFileKind : SyncedKind<LocalFilePayload>(
    "local.file",
    1,
    LocalFilePayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    fun key(title: LocalTitleId, path: String): String = RecordKeys.derive(name, title.type, title.folder, path)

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

    override val files: (LocalFilePayload) -> List<FileReference> = { payload ->
        payload.content.value.takeIf { it.sender == null }
            ?.let { listOf(it.file.reference(FileCategory.LOCAL_TITLE)) }
            .orEmpty()
    }

    override suspend fun apply(writes: LocalWrites, key: String, payload: LocalFilePayload): ApplyOutcome {
        val content = payload.content.value
        writes.database.sync_local_sourceQueries.upsertFile(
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
        )
        writes.takeInEntriesOf(LocalTitleId(payload.type, payload.folder), cause = key)
        return ApplyOutcome.Applied(null)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        writes.database.sync_local_sourceQueries.deleteFile(key)
        return ApplyOutcome.Applied(null)
    }
}
