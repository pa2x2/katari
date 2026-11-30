package app.katari.sync.server.web.route

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.SyncServices
import app.katari.sync.server.administration.AdminOutcome
import app.katari.sync.server.http.browserAddress
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.ACCOUNT_ACTIVITY_PATH
import app.katari.sync.server.web.page.ACCOUNT_PATH
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.INVITES_PATH
import app.katari.sync.server.web.page.ManagedAccountAction
import app.katari.sync.server.web.page.NEW_ACCOUNT_PATH
import app.katari.sync.server.web.page.NEW_INVITE_PATH
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.activity.ActivityFilter
import app.katari.sync.server.web.page.activity.ActivityPlace
import app.katari.sync.server.web.page.activity.respondActivity
import app.katari.sync.server.web.page.managedAccountPath
import app.katari.sync.server.web.page.managedActivityPath
import app.katari.sync.server.web.page.managedDeviceRemovalPath
import app.katari.sync.server.web.page.respondAccountReady
import app.katari.sync.server.web.page.respondAddAccountPage
import app.katari.sync.server.web.page.respondAdminStart
import app.katari.sync.server.web.page.respondDeleteAccountPage
import app.katari.sync.server.web.page.respondDisableAccountPage
import app.katari.sync.server.web.page.respondInviteReady
import app.katari.sync.server.web.page.respondLastAdmin
import app.katari.sync.server.web.page.respondManagedAccount
import app.katari.sync.server.web.page.respondNewInvitePage
import app.katari.sync.server.web.page.respondNotAllowed
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.page.respondRemoveAdminPage
import app.katari.sync.server.web.page.respondRemoveDevicePage
import app.katari.sync.server.web.page.respondResetCodeReady
import app.katari.sync.server.web.page.respondResetPasswordPage
import app.katari.sync.server.web.request.form
import app.katari.sync.server.web.request.visitor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post

internal fun Route.adminRoutes(services: SyncServices) {
    val administration = services.administration
    group("admin") {
        install(RequireAdmin)

        get(NEW_ACCOUNT_PATH) { call.respondAddAccountPage() }
        post(NEW_ACCOUNT_PATH) {
            val username = call.form["username"].orEmpty()
            val password = call.form["password"].orEmpty()
            if (password != call.form["repeat"]) {
                return@post call.respondAddAccountPage(
                    FormError(FormMessages.PASSWORDS_DIFFER, "repeat"),
                    username,
                    HttpStatusCode.BadRequest,
                )
            }
            when (val outcome = storage { administration.add(call.actorId, username, password) }) {
                is AdminOutcome.Done -> {
                    val code = storage { services.devices.issueLinkCode(outcome.value.id, issuedBy = null) }
                    call.respondAccountReady(
                        outcome.value.username,
                        code.code,
                        call.browserAddress(services.config.trustedProxies),
                    )
                }
                AdminOutcome.UsernameTaken ->
                    call.respondAddAccountPage(
                        FormError(FormMessages.USERNAME_TAKEN, "username"),
                        username,
                        HttpStatusCode.Conflict,
                    )
                AdminOutcome.InvalidUsername ->
                    call.respondAddAccountPage(
                        FormError(FormMessages.USERNAME_RULE, "username"),
                        username,
                        HttpStatusCode.BadRequest,
                    )
                AdminOutcome.InvalidPassword ->
                    call.respondAddAccountPage(
                        FormError(FormMessages.PASSWORD_RULE, "password"),
                        username,
                        HttpStatusCode.BadRequest,
                    )
                else -> call.respondRefusal(outcome)
            }
        }

        get(NEW_INVITE_PATH) { call.respondNewInvitePage() }
        post(INVITES_PATH) {
            val code = storage { services.invites.issue(call.actorId, call.form["note"]) }
            if (code == null) {
                call.respondNotAllowed()
            } else {
                call.respondInviteReady(code, call.browserAddress(services.config.trustedProxies))
            }
        }

        post("$INVITES_PATH/{id}/cancel") {
            val id = call.parameters["id"]?.toLongOrNull() ?: return@post call.respondNotFound()
            when (storage { services.invites.cancel(call.actorId, id) }) {
                true -> call.respondSeeOther(Notice.InviteCancelled.path("/"))
                false -> call.respondNotFound()
                null -> call.respondNotAllowed()
            }
        }

        get("/accounts/{id}") {
            val id = call.accountId() ?: return@get call.respondNotFound()
            if (id == call.actorId) return@get call.respondSeeOther(ACCOUNT_PATH)
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> call.respondManagedAccount(
                    outcome.value,
                    services.clock.now().toEpochMilliseconds(),
                )
                else -> call.respondRefusal(outcome)
            }
        }
        get("/accounts/{id}/activity") {
            val id = call.accountId() ?: return@get call.respondNotFound()
            if (id == call.actorId) return@get call.respondSeeOther(ACCOUNT_ACTIVITY_PATH)
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> call.respondActivity(
                    storage { services.activity.of(id) },
                    ActivityFilter.from(call.request.queryParameters),
                    ActivityPlace(
                        managedActivityPath(id),
                        managedAccountPath(id),
                        outcome.value.summary.username,
                        PageSection.Accounts,
                    ),
                    services.clock.now().toEpochMilliseconds(),
                )
                else -> call.respondRefusal(outcome)
            }
        }
        get("/accounts/{id}/devices/{device}/remove") {
            val id = call.accountId() ?: return@get call.respondNotFound()
            val deviceId =
                call.parameters["device"]?.toLongOrNull()?.let(::DeviceId) ?: return@get call.respondNotFound()
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> {
                    val device = outcome.value.devices.find { it.id == deviceId } ?: return@get call.respondNotFound()
                    call.respondRemoveDevicePage(
                        device,
                        services.clock.now().toEpochMilliseconds(),
                        removePath = managedDeviceRemovalPath(id, deviceId.value),
                        backPath = managedAccountPath(id),
                        section = PageSection.Accounts,
                    )
                }
                else -> call.respondRefusal(outcome)
            }
        }
        post("/accounts/{id}/devices/{device}/remove") {
            val id = call.accountId() ?: return@post call.respondNotFound()
            val deviceId =
                call.parameters["device"]?.toLongOrNull()?.let(::DeviceId) ?: return@post call.respondNotFound()
            when (val outcome = storage { administration.removeDevice(call.actorId, id, deviceId) }) {
                is AdminOutcome.Done ->
                    if (outcome.value) {
                        call.respondSeeOther(Notice.DeviceRemoved.path(managedAccountPath(id)))
                    } else {
                        call.respondNotFound()
                    }
                else -> call.respondRefusal(outcome)
            }
        }
        get(action(ManagedAccountAction.ResetPassword)) {
            val id = call.accountId() ?: return@get call.respondNotFound()
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> call.respondResetPasswordPage(id, outcome.value.summary.username)
                else -> call.respondRefusal(outcome)
            }
        }
        post(action(ManagedAccountAction.ResetPassword)) {
            val id = call.accountId() ?: return@post call.respondNotFound()
            when (val outcome = storage { administration.makeResetCode(call.actorId, id) }) {
                is AdminOutcome.Done -> {
                    val username = storage { services.storage.accounts.byId(id)?.username }.orEmpty()
                    call.respondResetCodeReady(
                        id,
                        username,
                        outcome.value,
                        call.browserAddress(services.config.trustedProxies),
                    )
                }
                else -> call.respondRefusal(outcome)
            }
        }
        get(action(ManagedAccountAction.SetAdmin)) {
            val id = call.accountId() ?: return@get call.respondNotFound()
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> when {
                    outcome.value.isLastEnabledAdmin -> call.respondLastAdmin()
                    outcome.value.summary.isAdmin -> call.respondRemoveAdminPage(outcome.value.summary)
                    else -> call.respondSeeOther(managedAccountPath(id))
                }
                else -> call.respondRefusal(outcome)
            }
        }
        post(action(ManagedAccountAction.SetAdmin)) {
            val id = call.accountId() ?: return@post call.respondNotFound()
            val admin = call.form["admin"].toBoolean()
            when (val outcome = storage { administration.setAdmin(call.actorId, id, admin) }) {
                // An admin who just demoted themselves has no account pages left to see.
                is AdminOutcome.Done -> call.respondSeeOther(
                    if (!admin && id == call.actorId) {
                        "/"
                    } else {
                        (if (admin) Notice.AdminMade else Notice.AdminRemoved)
                            .path(managedAccountPath(id))
                    },
                )
                else -> call.respondRefusal(outcome)
            }
        }
        get(action(ManagedAccountAction.SetDisabled)) {
            val id = call.accountId() ?: return@get call.respondNotFound()
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> when {
                    outcome.value.isLastEnabledAdmin -> call.respondLastAdmin()
                    !outcome.value.summary.isDisabled -> call.respondDisableAccountPage(outcome.value.summary)
                    else -> call.respondSeeOther(managedAccountPath(id))
                }
                else -> call.respondRefusal(outcome)
            }
        }
        post(action(ManagedAccountAction.SetDisabled)) {
            val id = call.accountId() ?: return@post call.respondNotFound()
            val disabled = call.form["disabled"].toBoolean()
            when (val outcome = storage { administration.setDisabled(call.actorId, id, disabled) }) {
                is AdminOutcome.Done -> call.respondSeeOther(
                    (if (disabled) Notice.AccountDisabled else Notice.AccountEnabled).path(managedAccountPath(id)),
                )
                else -> call.respondRefusal(outcome)
            }
        }
        get(action(ManagedAccountAction.Delete)) {
            val id = call.accountId() ?: return@get call.respondNotFound()
            when (val outcome = storage { administration.account(call.actorId, id) }) {
                is AdminOutcome.Done -> if (outcome.value.isLastEnabledAdmin) {
                    call.respondLastAdmin()
                } else {
                    call.respondDeleteAccountPage(outcome.value.summary)
                }
                else -> call.respondRefusal(outcome)
            }
        }
        post(action(ManagedAccountAction.Delete)) {
            val id = call.accountId() ?: return@post call.respondNotFound()
            when (val outcome = storage { administration.delete(call.actorId, id, call.form["username"].orEmpty()) }) {
                is AdminOutcome.Done -> call.respondSeeOther(Notice.AccountDeleted.path("/"))
                AdminOutcome.NotConfirmed -> {
                    val account =
                        storage { services.storage.accounts.summary(id) } ?: return@post call.respondNotFound()
                    call.respondDeleteAccountPage(
                        account,
                        FormError("That isn't this account's username, so nothing was deleted.", "username"),
                        HttpStatusCode.BadRequest,
                    )
                }
                else -> call.respondRefusal(outcome)
            }
        }
    }
}

/** The admin start page, at the address itself ([startRoute]). */
internal suspend fun ApplicationCall.respondAccountList(services: SyncServices) {
    when (val outcome = storage { services.administration.accounts(actorId) }) {
        is AdminOutcome.Done -> respondAdminStart(
            outcome.value,
            storage { services.versionRefusals.recent() },
            storage { services.invites.pending(actorId) }.orEmpty(),
            browserAddress(services.config.trustedProxies),
            services.clock.now().toEpochMilliseconds(),
        )
        else -> respondRefusal(outcome)
    }
}

private fun action(action: ManagedAccountAction): String = "/accounts/{id}/${action.segment}"

private val ApplicationCall.actorId: Long
    get() = checkNotNull(visitor.account).id

private fun RoutingCall.accountId(): Long? = parameters["id"]?.toLongOrNull()

private suspend fun ApplicationCall.respondRefusal(outcome: AdminOutcome<*>) {
    when (outcome) {
        AdminOutcome.NoSuchAccount -> respondNotFound()
        AdminOutcome.LastAdmin -> respondLastAdmin()
        else -> respondNotAllowed()
    }
}
