package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.InputType
import kotlinx.html.h1
import kotlinx.html.input
import kotlinx.html.p

/**
 * Asks before taking something away from an account on its page, since each acts at once on everyone using it:
 * disabling pauses all its devices, and removing admin ends managing the server. Giving either back needs no asking.
 */
internal suspend fun ApplicationCall.respondDisableAccountPage(account: AccountSummary) {
    val name = account.username
    respondAccessChange(
        account.id,
        heading = "Disable $name?",
        lede = when (account.devices) {
            0L -> "$name can't sign in until you enable the account again. Nothing is deleted."
            1L ->
                "$name's device pauses syncing and $name can't sign in until you enable the account again. " +
                    "Nothing is deleted."
            else ->
                "$name's ${account.devices} devices pause syncing and $name can't sign in until you enable the " +
                    "account again. Nothing is deleted."
        },
        action = ManagedAccountAction.SetDisabled,
        field = "disabled" to "true",
        confirm = "Disable",
    )
}

internal suspend fun ApplicationCall.respondRemoveAdminPage(account: AccountSummary) {
    val name = account.username
    respondAccessChange(
        account.id,
        heading = "Remove admin from $name?",
        lede = "$name can no longer manage this server's accounts. Their own account, devices and data stay as " +
            "they are.",
        action = ManagedAccountAction.SetAdmin,
        field = "admin" to "false",
        confirm = "Remove admin",
    )
}

private suspend fun ApplicationCall.respondAccessChange(
    accountId: Long,
    heading: String,
    lede: String,
    action: ManagedAccountAction,
    field: Pair<String, String>,
    confirm: String,
) {
    val token = visitor.formToken
    respondPage(confirm, section = PageSection.Accounts) {
        centreCard {
            h1 { +heading }
            p("lede") { +lede }
            postForm(managedAccountActionPath(accountId, action), token) {
                input(InputType.hidden, name = field.first) { value = field.second }
                actions {
                    linkButton("Cancel", managedAccountPath(accountId), ButtonStyle.Text)
                    submitButton(confirm, ButtonStyle.Filled)
                }
            }
        }
    }
}
