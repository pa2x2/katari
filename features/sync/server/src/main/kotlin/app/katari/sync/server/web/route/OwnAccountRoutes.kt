package app.katari.sync.server.web.route

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.SyncServices
import app.katari.sync.server.account.PasswordChangeOutcome
import app.katari.sync.server.account.WipeOutcome
import app.katari.sync.server.activity.DeviceRemover
import app.katari.sync.server.administration.OwnDeletionOutcome
import app.katari.sync.server.administration.isLastEnabledAdmin
import app.katari.sync.server.http.browserAddress
import app.katari.sync.server.http.clientAddress
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.ACCOUNT_ACTIVITY_PATH
import app.katari.sync.server.web.page.ACCOUNT_DELETE_PATH
import app.katari.sync.server.web.page.ACCOUNT_DEVICE_CODE_PATH
import app.katari.sync.server.web.page.ACCOUNT_PASSWORD_PATH
import app.katari.sync.server.web.page.ACCOUNT_PATH
import app.katari.sync.server.web.page.ACCOUNT_SYNCED_DATA_PATH
import app.katari.sync.server.web.page.DELETE_OWN_ACCOUNT_DIALOG
import app.katari.sync.server.web.page.DELETE_SYNCED_DATA_DIALOG
import app.katari.sync.server.web.page.FailedForm
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.SIGN_IN_PATH
import app.katari.sync.server.web.page.activity.ActivityFilter
import app.katari.sync.server.web.page.activity.ActivityPlace
import app.katari.sync.server.web.page.activity.respondActivity
import app.katari.sync.server.web.page.respondChangePasswordPage
import app.katari.sync.server.web.page.respondDeviceCode
import app.katari.sync.server.web.page.respondLastAdmin
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.page.respondOwnAccount
import app.katari.sync.server.web.request.WebCookies
import app.katari.sync.server.web.request.form
import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Every signed-in person's own account: their devices, password, synced data and the account itself. */
internal fun Route.ownAccountRoutes(services: SyncServices) {
    group("own account") {
        install(RequireSignIn)

        get(ACCOUNT_PATH) { call.respondOwnAccountPage(services) }
        get(ACCOUNT_ACTIVITY_PATH) {
            val activity = storage { services.activity.of(call.signedIn.id) }
            call.respondActivity(
                activity,
                ActivityFilter.from(call.request.queryParameters),
                ActivityPlace(ACCOUNT_ACTIVITY_PATH, ACCOUNT_PATH, "My account", PageSection.MyAccount),
                services.clock.now().toEpochMilliseconds(),
            )
        }
        post(ACCOUNT_DEVICE_CODE_PATH) {
            val account = call.signedIn
            val code = storage { services.devices.issueLinkCode(account.id, issuedBy = null) }
            call.respondDeviceCode(
                account.username,
                code.code,
                call.browserAddress(services.config.trustedProxies),
                call.visitor.formToken,
            )
        }
        post("/account/devices/{id}/remove") {
            val device = call.parameters["id"]?.toLongOrNull()?.let(::DeviceId) ?: return@post call.respondNotFound()
            val removed =
                storage {
                    services.devices.revoke(call.signedIn.id, device, DeviceRemover.OnWeb(call.signedIn.username))
                }
            if (removed) call.respondSeeOther(Notice.DeviceRemoved.path(ACCOUNT_PATH)) else call.respondNotFound()
        }

        get(ACCOUNT_PASSWORD_PATH) { call.respondChangePasswordPage() }
        post(ACCOUNT_PASSWORD_PATH) {
            val password = call.form["password"].orEmpty()
            if (password != call.form["repeat"]) {
                return@post call.respondChangePasswordPage(
                    FormError(FormMessages.PASSWORDS_DIFFER, "repeat"),
                    HttpStatusCode.BadRequest,
                )
            }
            val from = call.clientAddress(services.config.trustedProxies)
            val outcome = storage {
                services.passwordChange.change(call.signedIn, call.form["current"].orEmpty(), password, from)
            }
            when (outcome) {
                // Every session ended with the change, this one too; the browser gets a new one.
                PasswordChangeOutcome.Changed ->
                    call.signIn(services, call.signedIn.id, then = Notice.PasswordChanged.path(ACCOUNT_PATH))
                PasswordChangeOutcome.WrongPassword ->
                    call.respondChangePasswordPage(
                        FormError(FormMessages.WRONG_PASSWORD, "current"),
                        HttpStatusCode.Forbidden,
                    )
                PasswordChangeOutcome.InvalidPassword ->
                    call.respondChangePasswordPage(
                        FormError(FormMessages.PASSWORD_RULE, "password"),
                        HttpStatusCode.BadRequest,
                    )
                is PasswordChangeOutcome.Throttled -> call.respondChangePasswordPage(
                    FormError(FormMessages.tooManyAttempts(outcome.retryAfter)),
                    HttpStatusCode.TooManyRequests,
                )
            }
        }

        // A dialog's failed action leaves its address in the browser, which opened again shows the page it's on
        get(ACCOUNT_DELETE_PATH) { call.respondSeeOther(ACCOUNT_PATH) }
        post(ACCOUNT_DELETE_PATH) {
            val from = call.clientAddress(services.config.trustedProxies)
            val outcome = storage {
                services.accountDeletion.deleteOwn(call.signedIn, call.form["password"].orEmpty(), from)
            }
            when (outcome) {
                OwnDeletionOutcome.Deleted -> {
                    WebCookies.clearSession(call, services.config.trustedProxies)
                    call.respondSeeOther(Notice.OwnAccountDeleted.path(SIGN_IN_PATH))
                }
                OwnDeletionOutcome.WrongPassword -> call.respondOwnAccountPage(
                    services,
                    FailedForm(DELETE_OWN_ACCOUNT_DIALOG, FormError(FormMessages.WRONG_PASSWORD, "password")),
                    HttpStatusCode.Forbidden,
                )
                is OwnDeletionOutcome.Throttled -> call.respondOwnAccountPage(
                    services,
                    FailedForm(DELETE_OWN_ACCOUNT_DIALOG, FormError(FormMessages.tooManyAttempts(outcome.retryAfter))),
                    HttpStatusCode.TooManyRequests,
                )
                OwnDeletionOutcome.LastAdmin -> call.respondLastAdmin()
            }
        }

        get(ACCOUNT_SYNCED_DATA_PATH) { call.respondSeeOther(ACCOUNT_PATH) }
        post(ACCOUNT_SYNCED_DATA_PATH) {
            val from = call.clientAddress(services.config.trustedProxies)
            val outcome = storage { services.dataWipe.wipe(call.signedIn, call.form["password"].orEmpty(), from) }
            when (outcome) {
                WipeOutcome.Wiped -> call.respondSeeOther(Notice.SyncedDataDeleted.path(ACCOUNT_PATH))
                WipeOutcome.WrongPassword -> call.respondOwnAccountPage(
                    services,
                    FailedForm(DELETE_SYNCED_DATA_DIALOG, FormError(FormMessages.WRONG_PASSWORD, "password")),
                    HttpStatusCode.Forbidden,
                )
                is WipeOutcome.Throttled -> call.respondOwnAccountPage(
                    services,
                    FailedForm(DELETE_SYNCED_DATA_DIALOG, FormError(FormMessages.tooManyAttempts(outcome.retryAfter))),
                    HttpStatusCode.TooManyRequests,
                )
            }
        }
    }
}

/** My account, with [failed] shown again with its error when one of its forms failed. */
internal suspend fun ApplicationCall.respondOwnAccountPage(
    services: SyncServices,
    failed: FailedForm? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    val account = signedIn
    val (summary, accountStorage) = storage {
        services.storage.read {
            services.storage.accounts.summary(account.id)?.let { it to services.storage.accounts.storage(account.id) }
        }
    } ?: return respondNotFound()
    respondOwnAccount(
        summary,
        accountStorage,
        storage { services.devices.list(account.id) },
        storage { services.backups.list(account.id) },
        storage { services.storage.read { services.storage.isLastEnabledAdmin(account) } },
        browserAddress(services.config.trustedProxies),
        services.clock.now().toEpochMilliseconds(),
        failed,
        status,
    )
}
