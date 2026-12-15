package app.katari.sync.client.kind.upscaler

import app.katari.sync.client.payload.Stamped
import app.katari.sync.client.payload.SyncedFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * One file of an upscaling model the person added, by the model's key and the file's name. The key comes from the
 * files the model was added from, so the same model added on two devices is one, and series that pick it match.
 */
@Serializable
data class UpscalerFilePayload(
    @ProtoNumber(1) val model: String,
    @ProtoNumber(2) val fileName: String,
    @ProtoNumber(3) val file: Stamped<SyncedFile>,
)
