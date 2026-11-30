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
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.SIGN_IN_PATH
import app.katari.sync.server.web.page.activity.ActivityFilter
import app.katari.sync.server.web.page.activity.ActivityPlace
import app.katari.sync.server.web.page.activity.respondActivity
import app.katari.sync.server.web.page.ownDeviceRemovalPath
import app.katari.sync.server.web.page.respondChangePasswordPage
import app.katari.sync.server.web.page.respondDeleteOwnAccountPage
import app.katari.sync.server.web.page.respondDeleteSyncedDataPage
import app.katari.sync.server.web.page.respondDeviceCode
import app.katari.sync.server.web.page.respondLastAdmin
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.page.respondOwnAccount
import app.katari.sync.server.web.page.respondRemoveDevicePage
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

        get(ACCOUNT_PATH) {
            val account = call.signedIn
            val (summary, accountStorage) = storage {
                services.storage.read {
                    services.storage.accounts.summary(account.id)?.let {
                        it to
                            services.storage.accounts.storage(account.id)
                    }
                }
            } ?: return@get call.respondNotFound()
            val devices = storage { services.devices.list(account.id) }
            val backups = storage { services.backups.list(account.id) }
            call.respondOwnAccount(
                summary,
                accountStorage,
                devices,
                backups,
                call.isLastEnabledAdmin(services),
                call.browserAddress(services.config.trustedProxies),
                services.clock.now().toEpochMilliseconds(),
            )
        }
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
        get("/account/devices/{id}/remove") {
            val id = call.parameters["id"]?.toLongOrNull()?.let(::DeviceId) ?: return@get call.respondNotFound()
            val device = storage { services.devices.list(call.signedIn.id) }.devices.find { it.id == id }
                ?: return@get call.respondNotFound()
            call.respondRemoveDevicePage(
                device,
                services.clock.now().toEpochMilliseconds(),
                removePath = ownDeviceRemovalPath(id.value),
                backPath = ACCOUNT_PATH,
                section = PageSection.MyAccount,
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

        get(ACCOUNT_DELETE_PATH) {
            if (call.isLastEnabledAdmin(services)) return@get call.respondLastAdmin()
            call.respondDeleteOwnAccountPage(call.ownDeviceCount(services))
        }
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
                OwnDeletionOutcome.WrongPassword -> call.respondDeleteOwnAccountPage(
                    call.ownDeviceCount(services),
                    FormError(FormMessages.WRONG_PASSWORD, "password"),
                    HttpStatusCode.Forbidden,
                )
                is OwnDeletionOutcome.Throttled -> call.respondDeleteOwnAccountPage(
                    call.ownDeviceCount(services),
                    FormError(FormMessages.tooManyAttempts(outcome.retryAfter)),
                    HttpStatusCode.TooManyRequests,
                )
                OwnDeletionOutcome.LastAdmin -> call.respondLastAdmin()
            }
        }

        get(ACCOUNT_SYNCED_DATA_PATH) { call.respondDeleteSyncedDataPage() }
        post(ACCOUNT_SYNCED_DATA_PATH) {
            val from = call.clientAddress(services.config.trustedProxies)
            val outcome = storage { services.dataWipe.wipe(call.signedIn, call.form["password"].orEmpty(), from) }
            when (outcome) {
                WipeOutcome.Wiped -> call.respondSeeOther(Notice.SyncedDataDeleted.path(ACCOUNT_PATH))
                WipeOutcome.WrongPassword ->
                    call.respondDeleteSyncedDataPage(
                        FormError(FormMessages.WRONG_PASSWORD, "password"),
                        HttpStatusCode.Forbidden,
                    )
                is WipeOutcome.Throttled -> call.respondDeleteSyncedDataPage(
                    FormError(FormMessages.tooManyAttempts(outcome.retryAfter)),
                    HttpStatusCode.TooManyRequests,
                )
            }
        }
    }
}

private suspend fun ApplicationCall.isLastEnabledAdmin(services: SyncServices): Boolean =
    storage { services.storage.read { services.storage.isLastEnabledAdmin(signedIn) } }

private suspend fun ApplicationCall.ownDeviceCount(services: SyncServices): Int =
    storage { services.devices.list(signedIn.id) }.devices.size
