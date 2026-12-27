package app.katari.sync.records.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * What the server's page asked [device] to do with a title of the local source the account keeps. The device deletes it
 * once that is done; what came of it is in the [LocalHoldingPayload] it tells then.
 */
@Serializable
data class LibraryRequestPayload(
    /** As `entries.type` stores it. */
    @ProtoNumber(1) val type: String,
    /** The name of the title's folder. */
    @ProtoNumber(2) val folder: String,
    @ProtoNumber(3) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId,
    @ProtoNumber(4) val request: Stamped<LibraryRequest>,
)

@Serializable
data class LibraryRequest(
    /** Whether the title is to join the library there, rather than to leave it. */
    @ProtoNumber(1) val inLibrary: Boolean,
    /** The profile whose library it joins; empty for the default one. */
    @ProtoNumber(2) val profileUuid: String = "",
    /** The key of the category it joins in; empty where the profile's own settings say which. */
    @ProtoNumber(3) val categoryKey: String = "",
)
