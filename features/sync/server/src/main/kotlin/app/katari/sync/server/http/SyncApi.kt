package app.katari.sync.server.http

import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.SyncServices
import app.katari.sync.server.config.ServerConfig
import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.compression.Compression
import io.ktor.server.plugins.compression.deflate
import io.ktor.server.plugins.compression.matchContentType
import io.ktor.server.plugins.partialcontent.PartialContent
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import kotlin.time.Duration.Companion.seconds

/**
 * The sync API: the protocol of :features:sync:protocol over HTTP, as [app.katari.sync.protocol.http.SyncHttp] lays it
 * out.
 */
fun Application.syncApi(services: SyncServices) {
    install(Compression) {
        // The web page's too: one that lists a large library is megabytes long
        val answers = arrayOf(ProtobufContentType, ContentType.Text.Html, ContentType.Application.Json)
        encoder(AnswerGzip) { matchContentType(*answers) }
        deflate { matchContentType(*answers) }
        val largestBody = maxOf(
            services.config.maxRequestBytes,
            services.config.maxFileBytes,
            SyncHttp.MAX_PART_BYTES,
            services.config.maxBackupBytes,
        )
        // Ktor adds to its limit, so NO_LIMIT would overflow there and refuse every compressed request; 0 turns it off.
        maxDecodedContentLength = if (largestBody == ServerConfig.NO_LIMIT) 0 else largestBody
    }
    // A download cut off carries on from what the device has
    install(PartialContent)
    install(WebSockets) {
        // Under the idle timeouts of common reverse proxies, so a quiet live channel stays open.
        pingPeriodMillis = 30.seconds.inWholeMilliseconds
        timeoutMillis = 15.seconds.inWholeMilliseconds
        maxFrameSize = 64 * 1024
    }
    routing {
        infoRoutes(services)
        group("protocol version") {
            install(protocolVersionCheck(services.versionRefusals))
            registrationRoutes(services)
            group("device") {
                install(deviceAuthenticationPlugin(services.authentication))
                deviceRoutes(services)
                recordRoutes(services)
                fileRoutes(services)
                backupRoutes(services)
                liveRoute(services)
                messageRoutes(services)
            }
        }
    }
}
