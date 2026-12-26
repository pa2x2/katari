package app.katari.sync.server.web.page

import app.katari.sync.protocol.http.SyncHttp

internal const val SIGN_IN_PATH = "/sign-in"
internal const val SIGN_OUT_PATH = "/sign-out"
internal const val RESET_PASSWORD_PATH = "/reset-password"
internal const val ACCOUNT_PATH = SyncHttp.ACCOUNT_PAGE
internal const val ACCOUNT_PASSWORD_PATH = "/account/password"
internal const val ACCOUNT_SYNCED_DATA_PATH = "/account/synced-data"
internal const val ACCOUNT_DELETE_PATH = "/account/delete"
internal const val ACCOUNT_DEVICE_CODE_PATH = "/account/device-code"
internal const val ACCOUNT_ACTIVITY_PATH = "/account/activity"
internal const val ACCOUNT_BACKUPS_PATH = "/account/backups"
internal const val LOCAL_SOURCE_PATH = "/local-source"
internal const val NEW_ACCOUNT_PATH = "/accounts/new"
internal const val INVITES_PATH = "/invites"
internal const val NEW_INVITE_PATH = "/invites/new"
internal const val JOIN_PATH = "/join"

internal fun inviteCancelPath(inviteId: Long): String = "$INVITES_PATH/$inviteId/cancel"

internal fun ownDeviceRemovalPath(deviceId: Long): String = "/account/devices/$deviceId/remove"

internal fun ownBackupPath(backupId: Long): String = "$ACCOUNT_BACKUPS_PATH/$backupId"

internal fun ownBackupDeletionPath(backupId: Long): String = "${ownBackupPath(backupId)}/delete"

internal fun managedAccountPath(accountId: Long): String = "/accounts/$accountId"

internal fun managedActivityPath(accountId: Long): String = "${managedAccountPath(accountId)}/activity"

internal fun managedDeviceRemovalPath(accountId: Long, deviceId: Long): String =
    "${managedAccountPath(accountId)}/devices/$deviceId/remove"

internal fun managedAccountActionPath(accountId: Long, action: ManagedAccountAction): String =
    "${managedAccountPath(accountId)}/${action.segment}"

internal enum class ManagedAccountAction(val segment: String) {
    ResetPassword("password-reset"),
    SetAdmin("admin"),
    SetDisabled("disabled"),
    LimitStorage("storage-limit"),
    Delete("delete"),
}
