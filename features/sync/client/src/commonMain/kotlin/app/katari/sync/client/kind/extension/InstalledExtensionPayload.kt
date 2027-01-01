package app.katari.sync.client.kind.extension

import app.katari.sync.protocol.device.DeviceId
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/** Whether each of the account's devices has the extension [pkgName] installed, as it last changed there. */
@Serializable
data class InstalledExtensionPayload(
    @ProtoNumber(1) val pkgName: String,
    /** One per device that ever had it, in device order. */
    @ProtoNumber(2) val devices: List<DeviceInstall> = emptyList(),
    /** The last time the person uninstalled it on all their devices at once; null if they never did. */
    @ProtoNumber(3) val removal: ExtensionRemoval? = null,
)

/** One device's install or uninstall of an extension. */
@Serializable
data class DeviceInstall(
    @ProtoNumber(1) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId,
    @ProtoNumber(2) val installed: Boolean,
    /** Epoch milliseconds; 0 for an extension the device had before it kept its installs, at an unknown time. */
    @ProtoNumber(3) val changedAt: Long,
) {
    companion object {
        /** Later changes after earlier ones; of two at once, the one on the larger device id, then an install. */
        val ORDER: Comparator<DeviceInstall> =
            compareBy<DeviceInstall>({ it.changedAt }, { it.device.value }, { it.installed })
    }
}

/**
 * The person uninstalled an extension on all their devices at once. It asks the same of each of [devices] until one
 * of the account's devices installs the extension again. An app from before this field only offers the uninstall, as it
 * does any other.
 */
@Serializable
data class ExtensionRemoval(
    @ProtoNumber(1) @ProtoType(ProtoIntegerType.FIXED) val askedOn: DeviceId,
    /** Epoch milliseconds. */
    @ProtoNumber(2) val askedAt: Long,
    /** The account's other devices at the time: one that joins later brings extensions nobody was asked about. */
    @ProtoNumber(3) @ProtoType(ProtoIntegerType.FIXED) val devices: List<DeviceId>,
    /** The store it went with, whose other extensions are to go too; null when it was uninstalled by itself. */
    @ProtoNumber(4) val store: RemovedStore? = null,
) {
    companion object {
        val ORDER: Comparator<ExtensionRemoval> = compareBy({ it.askedAt }, { it.askedOn.value })
    }
}

/** What tells a removed store's extensions, and its name to the person. */
@Serializable
data class RemovedStore(
    @ProtoNumber(1) val indexUrl: String,
    @ProtoNumber(2) val name: String,
    @ProtoNumber(3) val signingKey: String? = null,
)
