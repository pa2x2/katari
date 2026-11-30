package app.katari.sync.server.http

import app.katari.sync.protocol.account.RedeemInviteRequest
import app.katari.sync.protocol.account.RedeemResetCodeRequest
import app.katari.sync.protocol.device.DeviceSyncingRequest
import app.katari.sync.protocol.device.LinkCodeAccountRequest
import app.katari.sync.protocol.device.RegisterDeviceRequest
import app.katari.sync.protocol.device.RevokeDeviceRequest
import app.katari.sync.protocol.error.SyncErrorCode
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.SyncServices
import app.katari.sync.server.activity.DeviceRemover
import app.katari.sync.server.device.LinkCodeLookupOutcome
import app.katari.sync.server.device.RegistrationOutcome
import app.katari.sync.server.invite.RedemptionOutcome
import app.katari.sync.server.resetcode.ResetOutcome
import app.katari.sync.server.storage.storage
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Need no token: this is how a device gets one. */
internal fun Route.registrationRoutes(services: SyncServices) {
    post(SyncHttp.REGISTER) {
        val request = call.receiveProto<RegisterDeviceRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        val from = call.clientAddress(services.config.trustedProxies)
        when (val outcome = storage { services.registration.register(request, from) }) {
            is RegistrationOutcome.Registered -> call.respondProto(outcome.response)
            RegistrationOutcome.Refused -> call.respondRefusal(SyncErrorCode.UNAUTHORIZED)
            RegistrationOutcome.Disabled -> call.respondRefusal(SyncErrorCode.ACCOUNT_DISABLED)
            is RegistrationOutcome.Throttled -> call.respondThrottled(outcome.retryAfter)
        }
    }
    post(SyncHttp.LINK_CODE_ACCOUNT) {
        val request = call.receiveProto<LinkCodeAccountRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        val from = call.clientAddress(services.config.trustedProxies)
        val outcome = storage {
            services.registration.lookUpCode(request.code, request.alsoInvites, request.alsoResetCodes, from)
        }
        when (outcome) {
            is LinkCodeLookupOutcome.Found -> call.respondProto(outcome.account)
            LinkCodeLookupOutcome.Refused -> call.respondRefusal(SyncErrorCode.UNAUTHORIZED)
            is LinkCodeLookupOutcome.Throttled -> call.respondThrottled(outcome.retryAfter)
        }
    }
    post(SyncHttp.REDEEM_INVITE) {
        val request = call.receiveProto<RedeemInviteRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        val from = call.clientAddress(services.config.trustedProxies)
        when (val outcome = storage { services.invites.redeem(request, from) }) {
            is RedemptionOutcome.Registered -> call.respondProto(outcome.response)
            RedemptionOutcome.Refused -> call.respondRefusal(SyncErrorCode.UNAUTHORIZED)
            is RedemptionOutcome.Throttled -> call.respondThrottled(outcome.retryAfter)
            RedemptionOutcome.UsernameTaken -> call.respondRefusal(SyncErrorCode.USERNAME_TAKEN)
            RedemptionOutcome.InvalidCredentials -> call.respondRefusal(SyncErrorCode.CREDENTIALS_BREAK_RULES)
        }
    }
    post(SyncHttp.REDEEM_RESET_CODE) {
        val request = call.receiveProto<RedeemResetCodeRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        val from = call.clientAddress(services.config.trustedProxies)
        when (
            val outcome = storage {
                services.resetCodes.redeem(request.code, request.password, request.device, from)
            }
        ) {
            is ResetOutcome.Reset -> call.respondProto(checkNotNull(outcome.registered))
            ResetOutcome.Refused -> call.respondRefusal(SyncErrorCode.UNAUTHORIZED)
            is ResetOutcome.Throttled -> call.respondThrottled(outcome.retryAfter)
            ResetOutcome.InvalidPassword -> call.respondRefusal(SyncErrorCode.CREDENTIALS_BREAK_RULES)
            ResetOutcome.Disabled -> call.respondRefusal(SyncErrorCode.ACCOUNT_DISABLED)
        }
    }
}

internal fun Route.deviceRoutes(services: SyncServices) {
    get(SyncHttp.DEVICES) {
        call.respondProto(storage { services.devices.list(call.device.accountId) })
    }
    post(SyncHttp.LINK_CODE) {
        call.respondProto(
            storage {
                services.devices.issueLinkCode(call.device.accountId, issuedBy = call.device.id)
            },
        )
    }
    post(SyncHttp.SYNCING) {
        val request = call.receiveProto<DeviceSyncingRequest>(services.config.maxRequestBytes)
        storage { services.devices.setSyncing(call.device, request.syncs) }
        call.respond(HttpStatusCode.NoContent)
    }
    post(SyncHttp.REVOKE) {
        val request = call.receiveProto<RevokeDeviceRequest>(services.config.maxRequestBytes)
        val revoked =
            storage {
                services.devices.revoke(call.device.accountId, request.device, DeviceRemover.ByDevice(call.device.id))
            }
        call.respond(if (revoked) HttpStatusCode.NoContent else HttpStatusCode.NotFound)
    }
}
