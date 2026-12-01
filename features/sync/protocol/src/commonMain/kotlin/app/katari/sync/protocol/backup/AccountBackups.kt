package app.katari.sync.protocol.backup

import app.katari.sync.protocol.device.DeviceId
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * The Katari backups the server keeps for an account: each device's own set, which it uploads and which outlives the
 * device's removal, and the backups the person uploaded on the account's web page. The server never reads them.
 */
@Serializable
data class AccountBackups(
    @ProtoNumber(1) val backups: List<AccountBackup> = emptyList(),
)

@Serializable
data class AccountBackup(
    @ProtoNumber(1) val id: Long,
    /** The device whose set it is; absent for a backup uploaded on the web page. */
    @ProtoNumber(2) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId? = null,
    /** That device's name as it last gave it, kept after the device is removed. */
    @ProtoNumber(3) val deviceName: String = "",
    /** Whether that device was removed from the account since. */
    @ProtoNumber(4) val deviceRemoved: Boolean = false,
    @ProtoNumber(5) val kind: BackupKind,
    /** When the backup was made, in epoch milliseconds, as the device that made it says. */
    @ProtoNumber(6) val madeAtMillis: Long,
    /** In bytes. */
    @ProtoNumber(7) val size: Long,
    /** How many profiles it holds; 0 when the server isn't told, as for a backup uploaded on the web page. */
    @ProtoNumber(8) val profiles: Int = 0,
)

@Serializable
enum class BackupKind {
    /** Made by the device's automatic backups. */
    @ProtoNumber(1)
    AUTOMATIC,

    /** Made by the person on the device. */
    @ProtoNumber(2)
    MANUAL,

    /** Uploaded on the account's web page. */
    @ProtoNumber(3)
    UPLOADED,
}
