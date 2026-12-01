package app.katari.sync.server.web.page

import kotlinx.html.FlowContent
import kotlinx.html.InputType

internal const val DELETE_SYNCED_DATA_DIALOG = "delete-synced-data"
internal const val DELETE_OWN_ACCOUNT_DIALOG = "delete-own-account"

/** Asks for [username]'s password before wiping what the account synced; its backups stay. */
internal fun FlowContent.deleteSyncedDataDialog(username: String, formToken: String, failed: FailedForm?) {
    confirmDialog(
        id = DELETE_SYNCED_DATA_DIALOG,
        opener = DialogOpener("Delete my synced data", ButtonStyle.Danger),
        heading = "Delete my synced data?",
        action = ACCOUNT_SYNCED_DATA_PATH,
        formToken = formToken,
        confirm = "Delete my synced data",
        confirmStyle = ButtonStyle.DangerFilled,
        pagePath = ACCOUNT_PATH,
        failed = failed,
        fields = { error -> passwordConfirmation(username, DELETE_SYNCED_DATA_DIALOG, error) },
    ) {
        +"This removes everything this account has synced to the server, records and files, and removes all its "
        +"devices. They stop syncing and keep everything they hold. Your account and its backups stay: a device "
        +"that signs in again sends everything it holds back to the server."
    }
}

/** Asks for [username]'s password before deleting the account, saying what its [devices] keep. */
internal fun FlowContent.deleteOwnAccountDialog(
    username: String,
    devices: Int,
    formToken: String,
    failed: FailedForm?,
) {
    confirmDialog(
        id = DELETE_OWN_ACCOUNT_DIALOG,
        opener = DialogOpener("Delete my account", ButtonStyle.Danger),
        heading = "Delete your account?",
        action = ACCOUNT_DELETE_PATH,
        formToken = formToken,
        confirm = "Delete my account",
        confirmStyle = ButtonStyle.DangerFilled,
        pagePath = ACCOUNT_PATH,
        failed = failed,
        fields = { error -> passwordConfirmation(username, DELETE_OWN_ACCOUNT_DIALOG, error) },
    ) {
        +"This removes $username and everything it synced to this server. "
        +when (devices) {
            0 -> ""
            1 -> "Your device stops syncing and keeps everything it holds. "
            else -> "Your $devices devices stop syncing and keep everything they hold. "
        }
        +"To sync again you'd need a new invite."
    }
}

private fun FlowContent.passwordConfirmation(username: String, dialog: String, error: FormError?) {
    hiddenUsername(username)
    field(
        "Password",
        "password",
        autocomplete = "current-password",
        type = InputType.password,
        error = error,
        id = "$dialog-password",
    )
}
