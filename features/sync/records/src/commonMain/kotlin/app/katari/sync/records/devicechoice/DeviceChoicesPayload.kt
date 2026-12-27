package app.katari.sync.records.devicechoice

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/** What [device] chose to sync, as it last told the account. */
@Serializable
data class DeviceChoicesPayload(
    @ProtoNumber(1) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId,
    @ProtoNumber(2) val choices: Stamped<PublishedChoices>,
)

/**
 * What a device chose by names, sorted, so the same choices always encode the same way. Its profiles are left out:
 * whether a device syncs a setting is told apart from the profile the setting is in, as it is on the device itself.
 */
@Serializable
data class PublishedChoices(
    @ProtoNumber(1) val dataOff: List<String> = emptyList(),
    @ProtoNumber(2) val areasOff: List<String> = emptyList(),
    @ProtoNumber(3) val settingsOff: List<String> = emptyList(),
    @ProtoNumber(4) val menusOff: List<String> = emptyList(),
    @ProtoNumber(5) val settingsOn: List<String> = emptyList(),
    @ProtoNumber(6) val dataOn: List<String> = emptyList(),
    /** Whether the device keeps the files of every local title, each of which joins its library by itself. */
    @ProtoNumber(7) val keepsLocalFiles: Boolean = false,
) {
    /** Whether the device takes the account's local titles, as its [dataOn] names that group. */
    val syncsLocalSource: Boolean get() = "LOCAL_SOURCE" in dataOn
}
