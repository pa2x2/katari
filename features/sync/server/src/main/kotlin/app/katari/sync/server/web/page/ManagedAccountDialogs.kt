package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.input

internal const val DELETE_ACCOUNT_DIALOG = "delete-account"

/** Asks before making [account]'s reset code (D009), saying that nothing changes until they use it. */
internal fun FlowContent.resetPasswordDialog(account: AccountSummary, formToken: String) {
    val name = account.username
    confirmDialog(
        id = "reset-password",
        opener = DialogOpener("Reset password", ButtonStyle.Outlined),
        heading = "Reset $name's password?",
        action = managedAccountActionPath(account.id, ManagedAccountAction.ResetPassword),
        formToken = formToken,
        confirm = "Make a reset code",
        confirmStyle = ButtonStyle.Filled,
        pagePath = managedAccountPath(account.id),
    ) {
        +"You get a one-time code to give $name. With it they choose a new password in Katari or here. Until then "
        +"their password still works, and their devices keep syncing either way."
    }
}

/*
 * Taking something away from an account asks first, since each acts at once on everyone using it: disabling pauses
 * all its devices, and removing admin ends managing the server. Giving either back needs no asking.
 */

internal fun FlowContent.removeAdminDialog(account: AccountSummary, formToken: String) {
    val name = account.username
    accessChangeDialog(
        account,
        formToken,
        id = "remove-admin",
        heading = "Remove admin from $name?",
        action = ManagedAccountAction.SetAdmin,
        field = "admin" to "false",
        confirm = "Remove admin",
    ) {
        +"$name can no longer manage this server's accounts. Their own account, devices and data stay as they are."
    }
}

internal fun FlowContent.disableAccountDialog(account: AccountSummary, formToken: String) {
    val name = account.username
    accessChangeDialog(
        account,
        formToken,
        id = "disable-account",
        heading = "Disable $name?",
        action = ManagedAccountAction.SetDisabled,
        field = "disabled" to "true",
        confirm = "Disable",
    ) {
        +when (account.devices) {
            0L -> "$name can't sign in until you enable the account again. Nothing is deleted."
            1L ->
                "$name's device pauses syncing and $name can't sign in until you enable the account again. " +
                    "Nothing is deleted."
            else ->
                "$name's ${account.devices} devices pause syncing and $name can't sign in until you enable the " +
                    "account again. Nothing is deleted."
        }
    }
}

private fun FlowContent.accessChangeDialog(
    account: AccountSummary,
    formToken: String,
    id: String,
    heading: String,
    action: ManagedAccountAction,
    field: Pair<String, String>,
    confirm: String,
    lede: FlowContent.() -> Unit,
) {
    confirmDialog(
        id = id,
        opener = DialogOpener(confirm, ButtonStyle.Outlined),
        heading = heading,
        action = managedAccountActionPath(account.id, action),
        formToken = formToken,
        confirm = confirm,
        confirmStyle = ButtonStyle.Filled,
        pagePath = managedAccountPath(account.id),
        fields = { input(InputType.hidden, name = field.first) { value = field.second } },
        lede = lede,
    )
}

/** Asks for [account]'s username, typed, before deleting it and everything it synced. */
internal fun FlowContent.deleteAccountDialog(account: AccountSummary, formToken: String, failed: FailedForm?) {
    confirmDialog(
        id = DELETE_ACCOUNT_DIALOG,
        opener = DialogOpener("Delete account", ButtonStyle.Danger),
        heading = "Delete ${account.username}?",
        action = managedAccountActionPath(account.id, ManagedAccountAction.Delete),
        formToken = formToken,
        confirm = "Delete account",
        confirmStyle = ButtonStyle.DangerFilled,
        pagePath = managedAccountPath(account.id),
        failed = failed,
        fields = { error ->
            field(
                "Type ${account.username} to confirm",
                "username",
                autocomplete = "off",
                error = error,
                id = "$DELETE_ACCOUNT_DIALOG-username",
            )
        },
    ) {
        +"This removes the account and everything it synced to this server, records and files."
        when (account.devices) {
            0L -> Unit
            1L -> +" Its device stops syncing and keeps everything it holds."
            else -> +" Its ${account.devices} devices stop syncing and keep everything they hold."
        }
    }
}
