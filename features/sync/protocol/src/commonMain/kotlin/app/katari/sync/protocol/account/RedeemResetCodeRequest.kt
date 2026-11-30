package app.katari.sync.protocol.account

import app.katari.sync.protocol.device.DeviceDescription
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Sets a new password with a one-time reset code an admin made on the server's web page for someone who forgot theirs,
 * and links the device sending it to that account in the same step: the answer is a
 * [app.katari.sync.protocol.device.RegisterDeviceResponse]. The code is used up only when the password is set, so a
 * refused one ([app.katari.sync.protocol.error.SyncErrorCode.ACCOUNT_DISABLED]) can be tried again later.
 */
@Serializable
data class RedeemResetCodeRequest(
    @ProtoNumber(1) val device: DeviceDescription,
    /** As the person typed it; case, dashes and spaces don't matter. */
    @ProtoNumber(2) val code: String,
    /** Must pass [AccountCredentials.isValidPassword]. */
    @ProtoNumber(3) val password: String,
)
