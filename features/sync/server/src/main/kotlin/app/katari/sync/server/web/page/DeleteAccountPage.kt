package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

internal suspend fun ApplicationCall.respondDeleteAccountPage(
    account: AccountSummary,
    error: FormError? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    val token = visitor.formToken
    respondPage("Delete ${account.username}", status, PageSection.Accounts) {
        centreCard {
            h1 { +"Delete ${account.username}?" }
            p("lede") {
                +"This removes the account and everything it synced to this server, records and files."
                when (account.devices) {
                    0L -> Unit
                    1L -> +" Its device stops syncing and keeps everything it holds."
                    else -> +" Its ${account.devices} devices stop syncing and keep everything they hold."
                }
            }
            formError(error)
            postForm(managedAccountActionPath(account.id, ManagedAccountAction.Delete), token) {
                field("Type ${account.username} to confirm", "username", autocomplete = "off", error = error)
                actions {
                    linkButton("Cancel", managedAccountPath(account.id), ButtonStyle.Text)
                    submitButton("Delete account", ButtonStyle.DangerFilled)
                }
            }
        }
    }
}
