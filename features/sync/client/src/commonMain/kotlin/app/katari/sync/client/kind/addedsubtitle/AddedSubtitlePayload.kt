package app.katari.sync.client.kind.addedsubtitle

import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A subtitle found on a service and added to an episode: which of the service's files it is, what the service said of
 * it, and the file itself.
 */
@Serializable
data class AddedSubtitlePayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val chapterKey: String,
    @ProtoNumber(3) val service: String,
    @ProtoNumber(4) val serviceFileId: String,
    @ProtoNumber(5) val release: String,
    /** A BCP 47 language tag. */
    @ProtoNumber(6) val language: String,
    /** The file's format, such as "srt". */
    @ProtoNumber(7) val format: String,
    @ProtoNumber(8) val addedAt: Long,
    /** Null until the device that added it has its file. */
    @ProtoNumber(9) val file: Stamped<SyncedFile?> = Stamped(null, Stamped.UNKNOWN_EDIT),
)
