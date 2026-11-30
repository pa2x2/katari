package app.katari.sync.server.web.page

import app.katari.sync.server.administration.ManagedAccount
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.input
import kotlinx.html.p

/** One account's page for an admin: its devices and everything an admin can do to it. */
internal suspend fun ApplicationCall.respondManagedAccount(managed: ManagedAccount, nowMillis: Long) {
    val token = visitor.formToken
    val account = managed.summary
    val keepsAdmin = managed.isLastEnabledAdmin
    respondPage(account.username, section = PageSection.Accounts) {
        a(href = "/", classes = "back") { +"← Accounts" }
        notice(this@respondManagedAccount)
        div("title") {
            h1 { +account.username }
            accountTags(account.isAdmin, account.isDisabled, isYou = account.id == visitor.account?.id)
        }
        p("lede") { accountSummaryLine(account, nowMillis) }
        div("card") {
            h2 { +"Devices" }
            deviceTable(
                managed.devices,
                nowMillis,
                emptyText = "No devices are linked to this account.",
                removalPath = { managedDeviceRemovalPath(account.id, it.id.value) },
            )
        }
        div("card") {
            h2 { +"Manage" }
            setting("Password", "Make a reset code they choose a new password with. Their password works until then.") {
                linkButton(
                    "Reset password",
                    managedAccountActionPath(account.id, ManagedAccountAction.ResetPassword),
                    ButtonStyle.Outlined,
                )
            }
            val adminText = when {
                !account.isAdmin -> "Admins manage every account on this server."
                keepsAdmin -> "This is the only enabled admin, so it stays an admin."
                else -> "Take away managing the server's accounts."
            }
            setting("Admin", adminText) {
                postForm(managedAccountActionPath(account.id, ManagedAccountAction.SetAdmin), token) {
                    input(InputType.hidden, name = "admin") { value = (!account.isAdmin).toString() }
                    val label = if (account.isAdmin) "Remove admin" else "Make admin"
                    submitButton(label, ButtonStyle.Outlined, enabled = !keepsAdmin)
                }
            }
            val accessText = when {
                account.isDisabled -> "Disabled: its devices don't sync and it can't sign in."
                keepsAdmin -> "The only enabled admin can't be disabled."
                else -> "Its devices stop syncing and it can't sign in. Its data stays."
            }
            setting("Access", accessText) {
                postForm(managedAccountActionPath(account.id, ManagedAccountAction.SetDisabled), token) {
                    input(InputType.hidden, name = "disabled") { value = (!account.isDisabled).toString() }
                    val label = if (account.isDisabled) "Enable" else "Disable"
                    submitButton(label, ButtonStyle.Outlined, enabled = !keepsAdmin)
                }
            }
        }
        div("card") {
            h2 { +"Danger zone" }
            setting("Delete account", "Remove the account, its synced data and files. Its devices keep theirs.") {
                if (keepsAdmin) {
                    submitButton("Delete account", ButtonStyle.Danger, enabled = false)
                } else {
                    linkButton(
                        "Delete account",
                        managedAccountActionPath(account.id, ManagedAccountAction.Delete),
                        ButtonStyle.Danger,
                    )
                }
            }
        }
    }
}
