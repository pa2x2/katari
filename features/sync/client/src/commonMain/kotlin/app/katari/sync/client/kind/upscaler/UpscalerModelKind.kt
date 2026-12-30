package app.katari.sync.client.kind.upscaler

import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.want
import app.katari.sync.client.file.local.wanted
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.file.isPlainFileName

/**
 * The upscaling models the person added, keyed by model key. Local ref: `[key]` ([FileOwner.Upscaler]). A device
 * keeps its models for every profile, so the records name none. Models are files, not rows, so no trigger captures
 * them: adding or removing one is heard from the app's file store
 * ([app.katari.sync.client.file.capture.FileCapture]). Removing a model deletes its record, which removes it from
 * every device and releases its file on the server; two devices adding one model built differently keep the later.
 */
object UpscalerModelKind : SyncedKind<UpscalerModelPayload>(
    "upscaler.model",
    1,
    UpscalerModelPayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val dataGroup = DataGroup.UPSCALERS

    override val capture = emptyList<CaptureTrigger>()

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<UpscalerModelPayload> {
        val owner = FileOwner.of(FileCategory.UPSCALER, ref) as FileOwner.Upscaler
        val file = reads.database.wanted(owner)?.file ?: return LocalRead.Missing
        return LocalRead.Found(key = RecordKeys.derive(name, owner.key)) { previous, stamps ->
            UpscalerModelPayload(owner.key, stamps.field(2, file, previous?.file))
        }
    }

    override fun merge(local: UpscalerModelPayload, incoming: UpscalerModelPayload) =
        local.copy(file = latest(local.file, incoming.file))

    override val deletionTakesData = true

    override fun fileSetAt(payload: UpscalerModelPayload) = payload.file.at

    override val files: (UpscalerModelPayload) -> List<FileReference> = { payload ->
        listOf(payload.file.value.reference(FileCategory.UPSCALER))
    }

    /**
     * Names the model's file; it is put in place after the transaction. A key that isn't a plain file name, which the
     * app never makes, is not written anywhere.
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: UpscalerModelPayload): ApplyOutcome {
        if (!isPlainFileName(payload.key)) return ApplyOutcome.Applied(null)
        val owner = FileOwner.Upscaler(payload.key)
        writes.database.want(owner, payload.file.value)
        return ApplyOutcome.Applied(owner.ref)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.want(FileOwner.of(FileCategory.UPSCALER, it), null) }
        return ApplyOutcome.Applied(null)
    }
}
