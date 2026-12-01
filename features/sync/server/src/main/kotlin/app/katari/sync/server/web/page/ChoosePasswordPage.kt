package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

/** Where someone signed out enters a reset code from their admin and picks their new password (D009). */
internal suspend fun ApplicationCall.respondChoosePasswordPage(
    error: FormError? = null,
    code: String = "",
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    val token = visitor.formToken
    respondPage("Choose a new password", status) {
        centreCard {
            h1 { +"Choose a new password" }
            p("lede") { +"Enter the reset code from your server's admin and the password you'll sign in with." }
            formError(error)
            postForm(RESET_PASSWORD_PATH, token) {
                field("Reset code", "code", autocomplete = "one-time-code", value = code, code = true, error = error)
                newPasswordFields("New password", "Repeat new password", error)
                actions {
                    linkButton("Cancel", SIGN_IN_PATH, ButtonStyle.Text)
                    submitButton("Save and sign in", ButtonStyle.Filled)
                }
            }
        }
    }
}
