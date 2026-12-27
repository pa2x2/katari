package app.katari.sync.records.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/** What [device] has of a title of the local source the account keeps, as it last told the account. */
@Serializable
data class LocalHoldingPayload(
    /** As `entries.type` stores it. */
    @ProtoNumber(1) val type: String,
    /** The name of the title's folder. */
    @ProtoNumber(2) val folder: String,
    @ProtoNumber(3) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId,
    @ProtoNumber(4) val held: Stamped<HeldTitle>,
)

@Serializable
data class HeldTitle(
    /** Whether the title is in a library there. */
    @ProtoNumber(1) val inLibrary: Boolean = false,
    /** The files the person put there that the server has as well. */
    @ProtoNumber(2) val own: HeldFiles = HeldFiles(),
    @ProtoNumber(3) val downloaded: HeldFiles = HeldFiles(),
) {
    val isNothing: Boolean get() = this == HeldTitle()

    val files: HeldFiles get() = HeldFiles(own.count + downloaded.count, own.bytes + downloaded.bytes)
}

@Serializable
data class HeldFiles(@ProtoNumber(1) val count: Int = 0, @ProtoNumber(2) val bytes: Long = 0)
