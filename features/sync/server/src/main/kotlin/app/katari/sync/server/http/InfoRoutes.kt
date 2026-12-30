package app.katari.sync.server.http

import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.server.ServerInfo
import app.katari.sync.server.SyncServices
import app.katari.sync.server.storage.storage
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Health check for the container, answering once the database can be read. */
internal const val HEALTH_PATH = "/health"

/** Reachable without the version header or a token. */
internal fun Route.infoRoutes(services: SyncServices) {
    get(SyncHttp.INFO) {
        call.respondProto(
            ServerInfo(
                instanceId = services.storage.instanceId,
                protocolVersions = SupportedProtocolVersions,
                needsSetup = services.firstAdminSetup.setupCode != null,
                time = services.clock.now().toEpochMilliseconds(),
            ),
        )
    }
    get(HEALTH_PATH) {
        storage { services.storage.accounts.count() }
        call.respondText("ok")
    }
}
