package app.katari.sync.client.kind.upscaler

import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.want
import app.katari.sync.client.file.local.wanted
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
 * The files of the upscaling models the person added, one record per file, keyed by the model's key and the file's
 * name. Local ref: `[model, file_name]` ([FileOwner.UpscalerFile]). A device keeps its models for every profile, so
 * the records name none. Models are files, not rows, so no trigger captures them: adding or removing one is heard
 * from the app's file store ([app.katari.sync.client.file.capture.FileCapture]). Removing a model deletes its files'
 * records, which removes it from every device and releases its files on the server; a model shows on a device once
 * all of its files are there.
 */
object UpscalerFileKind : SyncedKind<UpscalerFilePayload>(
    "upscaler.file",
    1,
    UpscalerFilePayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val dataGroup = DataGroup.UPSCALERS

    override val capture = emptyList<CaptureTrigger>()

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<UpscalerFilePayload> {
        val owner = FileOwner.of(FileCategory.UPSCALER, ref) as FileOwner.UpscalerFile
        val file = reads.database.wanted(owner)?.file ?: return LocalRead.Missing
        return LocalRead.Found(key = RecordKeys.derive(name, owner.model, owner.fileName)) { previous, stamps ->
            UpscalerFilePayload(owner.model, owner.fileName, stamps.field(3, file, previous?.file))
        }
    }

    override fun merge(local: UpscalerFilePayload, incoming: UpscalerFilePayload) =
        local.copy(file = latest(local.file, incoming.file))

    override val files: (UpscalerFilePayload) -> List<FileReference> = { payload ->
        listOf(payload.file.value.reference(FileCategory.UPSCALER))
    }

    /**
     * Names the model's file; it is put in place after the transaction. A key or name that isn't a plain file name,
     * which the app never makes, is not written anywhere; the app's store refuses names its models don't have.
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: UpscalerFilePayload): ApplyOutcome {
        if (!isPlainName(payload.model) || !isPlainName(payload.fileName)) return ApplyOutcome.Applied(null)
        val owner = FileOwner.UpscalerFile(payload.model, payload.fileName)
        writes.database.want(owner, payload.file.value)
        return ApplyOutcome.Applied(owner.ref)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.want(FileOwner.of(FileCategory.UPSCALER, it), null) }
        return ApplyOutcome.Applied(null)
    }

    private fun isPlainName(name: String): Boolean = name.isNotBlank() &&
        name.none { it == '/' || it == '\\' || it.code < 0x20 } &&
        name != "." && name != ".."
}
