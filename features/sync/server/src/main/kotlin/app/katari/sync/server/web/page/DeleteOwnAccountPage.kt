package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import kotlinx.html.InputType
import kotlinx.html.h1
import kotlinx.html.p

internal suspend fun ApplicationCall.respondDeleteOwnAccountPage(
    devices: Int,
    error: FormError? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    val token = visitor.formToken
    val username = checkNotNull(visitor.account).username
    respondPage("Delete my account", status, PageSection.MyAccount) {
        centreCard {
            h1 { +"Delete your account?" }
            p("lede") {
                +"This removes $username and everything it synced to this server. "
                +when (devices) {
                    0 -> ""
                    1 -> "Your device stops syncing and keeps everything it holds. "
                    else -> "Your $devices devices stop syncing and keep everything they hold. "
                }
                +"To sync again you'd need a new invite."
            }
            formError(error)
            postForm(ACCOUNT_DELETE_PATH, token) {
                hiddenUsername(username)
                field(
                    "Password",
                    "password",
                    autocomplete = "current-password",
                    type = InputType.password,
                    error = error,
                )
                actions {
                    linkButton("Cancel", ACCOUNT_PATH, ButtonStyle.Text)
                    submitButton("Delete my account", ButtonStyle.DangerFilled)
                }
            }
        }
    }
}
