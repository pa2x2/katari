package app.katari.sync.server.web.route

import app.katari.sync.server.SyncServices
import app.katari.sync.server.account.FirstAdminOutcome
import app.katari.sync.server.http.clientAddress
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.respondSetupPage
import app.katari.sync.server.web.request.SETUP_PATH
import app.katari.sync.server.web.request.form
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Until setup, every page is the setup page ([app.katari.sync.server.web.request.webRequests]); this takes its form. */
internal fun Route.setupRoutes(services: SyncServices) {
    get(SETUP_PATH) { call.respondRedirect("/") }
    post(SETUP_PATH) {
        val form = call.form
        val username = form["username"].orEmpty()
        val password = form["password"].orEmpty()
        if (password != form["repeat"]) {
            return@post call.respondSetupPage(
                FormError(FormMessages.PASSWORDS_DIFFER, "repeat"),
                username,
                HttpStatusCode.BadRequest,
            )
        }
        val from = call.clientAddress(services.config.trustedProxies)
        val outcome = storage {
            services.firstAdminSetup.createAdmin(form["code"].orEmpty(), username, password, from)
        }
        when (outcome) {
            is FirstAdminOutcome.Created -> call.signIn(services, outcome.account.id)
            FirstAdminOutcome.AlreadySetUp -> call.respondSeeOther("/")
            FirstAdminOutcome.WrongCode -> call.respondSetupPage(
                FormError("That setup code isn't right. Check the server log; a restart prints a new one.", "code"),
                username,
                HttpStatusCode.Forbidden,
            )
            is FirstAdminOutcome.Throttled -> call.respondSetupPage(
                FormError(FormMessages.tooManyAttempts(outcome.retryAfter)),
                username,
                HttpStatusCode.TooManyRequests,
            )
            FirstAdminOutcome.InvalidUsername ->
                call.respondSetupPage(
                    FormError(FormMessages.USERNAME_RULE, "username"),
                    username,
                    HttpStatusCode.BadRequest,
                )
            FirstAdminOutcome.InvalidPassword ->
                call.respondSetupPage(
                    FormError(FormMessages.PASSWORD_RULE, "password"),
                    username,
                    HttpStatusCode.BadRequest,
                )
        }
    }
}
