package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.details
import kotlinx.html.h1
import kotlinx.html.p
import kotlinx.html.summary

internal suspend fun ApplicationCall.respondSignInPage(
    error: FormError? = null,
    username: String = "",
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    val token = visitor.formToken
    respondPage("Sign in", status) {
        notice(this@respondSignInPage)
        centreCard {
            h1 { +"Sign in" }
            p("lede") { +"See your devices and synced data on this server." }
            formError(error)
            postForm(SIGN_IN_PATH, token) {
                field("Username", "username", autocomplete = "username", value = username)
                field("Password", "password", autocomplete = "current-password", type = InputType.password)
                details("forgot") {
                    summary { +"Forgot your password?" }
                    p("hint") {
                        +"Only the admin of this server can reset it. Ask them for a reset code, then "
                        a(href = RESET_PASSWORD_PATH) { +"enter it here" }
                        +"."
                    }
                }
                actions { submitButton("Sign in", ButtonStyle.Filled) }
            }
        }
    }
}
