package app.katari.sync.server.http

import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.pull.GroupRequest
import app.katari.sync.protocol.pull.KindsRequest
import app.katari.sync.protocol.pull.PullRequest
import app.katari.sync.protocol.push.PushRequest
import app.katari.sync.server.SyncServices
import app.katari.sync.server.record.PullOutcome
import app.katari.sync.server.storage.storage
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

internal fun Route.recordRoutes(services: SyncServices) {
    post(SyncHttp.PUSH) {
        val request = call.receiveProto<PushRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        call.respondProto(storage { services.push.push(call.device, request, call.protocolVersion) })
    }
    post(SyncHttp.PULL) {
        val request = call.receiveProto<PullRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        val outcome = storage {
            request.device?.let { services.devices.describe(call.device, it) }
            services.pull.pull(call.device, request, call.protocolVersion)
        }
        when (outcome) {
            is PullOutcome.Page -> call.respondProto(outcome.page)
            is PullOutcome.Refused -> call.respondRefusal(outcome.code)
        }
    }
    post(SyncHttp.GROUP) {
        val request = call.receiveProto<GroupRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        call.respondProto(storage { services.ahead.group(call.device.accountId, request, call.protocolVersion) })
    }
    post(SyncHttp.KINDS) {
        val request = call.receiveProto<KindsRequest>(services.config.maxRequestBytes)
        RequestChecks.check(request)
        call.respondProto(storage { services.ahead.kinds(call.device.accountId, request, call.protocolVersion) })
    }
    get(SyncHttp.SNAPSHOT) {
        call.respondProto(storage { services.snapshot.of(call.device.accountId) })
    }
}
