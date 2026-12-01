package app.katari.sync.server.web.route

import app.katari.sync.server.SyncServices
import app.katari.sync.server.account.PasswordCheckOutcome
import app.katari.sync.server.http.clientAddress
import app.katari.sync.server.resetcode.ResetOutcome
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.ACCOUNT_PATH
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.RESET_PASSWORD_PATH
import app.katari.sync.server.web.page.SIGN_IN_PATH
import app.katari.sync.server.web.page.SIGN_OUT_PATH
import app.katari.sync.server.web.page.respondChoosePasswordPage
import app.katari.sync.server.web.page.respondSignInPage
import app.katari.sync.server.web.request.WebCookies
import app.katari.sync.server.web.request.form
import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

internal fun Route.signInRoutes(services: SyncServices) {
    get(SIGN_IN_PATH) {
        if (call.visitor.account != null) call.respondRedirect("/") else call.respondSignInPage()
    }
    post(SIGN_IN_PATH) {
        val username = call.form["username"].orEmpty()
        val password = call.form["password"].orEmpty()
        val from = call.clientAddress(services.config.trustedProxies)
        when (val check = storage { services.passwordCheck.check(username, password, from) }) {
            is PasswordCheckOutcome.Matched -> if (check.account.isDisabled) {
                call.respondSignInPage(
                    FormError(FormMessages.ACCOUNT_DISABLED),
                    username,
                    HttpStatusCode.Forbidden,
                )
            } else {
                call.signIn(services, check.account.id)
            }
            PasswordCheckOutcome.Wrong ->
                call.respondSignInPage(FormError("Wrong username or password."), username, HttpStatusCode.Unauthorized)
            is PasswordCheckOutcome.Throttled -> call.respondSignInPage(
                FormError(FormMessages.tooManyAttempts(check.retryAfter)),
                username,
                HttpStatusCode.TooManyRequests,
            )
        }
    }
    get(RESET_PASSWORD_PATH) {
        if (call.visitor.account != null) call.respondRedirect("/") else call.respondChoosePasswordPage()
    }
    post(RESET_PASSWORD_PATH) {
        val code = call.form["code"].orEmpty()
        val password = call.form["password"].orEmpty()
        if (password != call.form["repeat"]) {
            return@post call.respondChoosePasswordPage(
                FormError(FormMessages.PASSWORDS_DIFFER, "repeat"),
                code,
                HttpStatusCode.BadRequest,
            )
        }
        val from = call.clientAddress(services.config.trustedProxies)
        when (val outcome = storage { services.resetCodes.redeem(code, password, device = null, from) }) {
            is ResetOutcome.Reset ->
                call.signIn(services, outcome.account.id, then = Notice.PasswordChanged.path(ACCOUNT_PATH))
            ResetOutcome.Refused -> call.respondChoosePasswordPage(
                FormError(FormMessages.RESET_CODE_REFUSED, "code"),
                code,
                HttpStatusCode.Unauthorized,
            )
            ResetOutcome.InvalidPassword -> call.respondChoosePasswordPage(
                FormError(FormMessages.PASSWORD_RULE, "password"),
                code,
                HttpStatusCode.BadRequest,
            )
            ResetOutcome.Disabled -> call.respondChoosePasswordPage(
                FormError(FormMessages.ACCOUNT_DISABLED),
                code,
                HttpStatusCode.Forbidden,
            )
            is ResetOutcome.Throttled -> call.respondChoosePasswordPage(
                FormError(FormMessages.tooManyAttempts(outcome.retryAfter)),
                code,
                HttpStatusCode.TooManyRequests,
            )
        }
    }
    post(SIGN_OUT_PATH) {
        call.visitor.sessionToken?.let { storage { services.webSessions.end(it) } }
        WebCookies.clearSession(call, services.config.trustedProxies)
        call.respondSeeOther(SIGN_IN_PATH)
    }
}

/**
 * Starts a new web session for [accountId] in this browser, ending the one it had, and goes to [then]. A new token on
 * every sign-in, so a session token planted in the browser beforehand never becomes a signed-in one.
 */
internal suspend fun ApplicationCall.signIn(services: SyncServices, accountId: Long, then: String = "/") {
    val previous = visitor.sessionToken
    val token = storage {
        previous?.let(services.webSessions::end)
        services.webSessions.start(accountId)
    }
    WebCookies.setSession(this, token, services.config.trustedProxies)
    respondSeeOther(then)
}
