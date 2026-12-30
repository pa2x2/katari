package app.katari.sync.server.web.request

import app.katari.sync.server.SyncServices
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.RESET_PASSWORD_PATH
import app.katari.sync.server.web.page.SIGN_IN_PATH
import app.katari.sync.server.web.page.respondFormExpired
import app.katari.sync.server.web.page.respondServerFailure
import app.katari.sync.server.web.page.respondSetupPage
import io.ktor.http.HttpMethod
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.RouteScopedPlugin
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.hooks.CallFailed
import io.ktor.server.application.log
import io.ktor.server.engine.defaultExceptionStatusCode
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import kotlinx.coroutines.CancellationException

internal const val SETUP_PATH = "/setup"

private val READING = setOf(HttpMethod.Get, HttpMethod.Head)

/** Where the forms shown only before signing in are sent. */
private val SIGNED_OUT_FORM_PATHS = setOf(SETUP_PATH, SIGN_IN_PATH, RESET_PASSWORD_PATH)

/**
 * Runs before every web page route, so none can skip it: finds the visitor ([WebVisitor]), refuses any request to
 * change something whose form token is not the visitor's ([FormTokens]) before its handler runs, shows the setup page
 * in place of every page until the server has its admin account, and answers a route that fails unexpectedly with a
 * page rather than an empty 500.
 */
internal fun webRequests(services: SyncServices): RouteScopedPlugin<Unit> =
    createRouteScopedPlugin("WebRequests") {
        onCall { call ->
            val isChange = call.request.httpMethod !in READING
            val sentSignedOutForm = isChange && call.request.path() in SIGNED_OUT_FORM_PATHS
            val visitor = storage { call.findVisitor(services, sentSignedOutForm) }
            call.attributes.put(WebVisitorKey, visitor)
            if (isChange) {
                val form = call.readForm()
                call.attributes.put(FormKey, form)
                if (!FormTokens.matches(call.sentFormToken(form), visitor.formToken)) {
                    call.respondFormExpired()
                    return@onCall
                }
            }
            val settingUp = isChange && call.request.path() == SETUP_PATH
            if (services.firstAdminSetup.setupCode != null && !settingUp) call.respondSetupPage()
        }
        onCallRespond { call -> WebSecurityHeaders.apply(call) }
        on(CallFailed) { call, cause ->
            // A refusal Ktor answers with its own status (a form too large) and a dropped connection stay as they are.
            if (cause is CancellationException || defaultExceptionStatusCode(cause) != null) return@on
            call.application.log.error("Web page ${call.request.path()} failed", cause)
            call.respondServerFailure()
        }
    }

/**
 * A visitor who [sentSignedOutForm] counts as not signed in, as when the form was shown: the browser may have signed in
 * since, in another tab or by the form being sent twice, and the form still carries the token from before.
 */
private fun ApplicationCall.findVisitor(services: SyncServices, sentSignedOutForm: Boolean): WebVisitor {
    val trustedProxies = services.config.trustedProxies
    val sessionToken = request.cookies[WebCookies.SESSION]?.takeIf(String::isNotEmpty)
    if (sessionToken != null) {
        val account = services.webSessions.accountOf(sessionToken)
        if (account != null && !sentSignedOutForm) {
            return WebVisitor(
                account,
                sessionToken,
                FormTokens.forSession(sessionToken),
                newerServer = services.updates.available.takeIf { account.isAdmin },
            )
        }
        if (account == null) WebCookies.clearSession(this, trustedProxies)
    }
    val formToken = request.cookies[WebCookies.FORM]?.takeIf(String::isNotEmpty)
        ?: FormTokens.newAnonymous(services.random).also { WebCookies.setForm(this, it, trustedProxies) }
    return WebVisitor(account = null, sessionToken, formToken)
}
