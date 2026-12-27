package app.katari.sync.client.kind.upscaler

import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * An upscaling model the person added, by its key and the one file that holds it. The key comes from the files the
 * model was added from, so the same model added on two devices is one, and series that pick it match.
 */
@Serializable
data class UpscalerModelPayload(
    @ProtoNumber(1) val key: String,
    @ProtoNumber(2) val file: Stamped<SyncedFile>,
)
