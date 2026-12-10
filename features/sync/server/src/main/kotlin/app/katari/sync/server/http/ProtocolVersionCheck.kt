package app.katari.sync.server.http

import app.katari.sync.protocol.error.SyncErrorCode
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.protocol.version.ProtocolVersionRange
import app.katari.sync.protocol.version.SyncProtocolVersion
import app.katari.sync.server.device.VersionRefusals
import app.katari.sync.server.storage.storage
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.RouteScopedPlugin
import io.ktor.server.application.createRouteScopedPlugin

/** The protocol versions this server speaks; raising the oldest drops apps that have not updated. */
internal val SupportedProtocolVersions = ProtocolVersionRange(oldest = 1, newest = SyncProtocolVersion.CURRENT)

/**
 * Refuses calls from an app whose protocol version this server does not speak, or that sends none, and notes a
 * version it doesn't speak in [refusals], so the person running the server learns of it.
 */
internal fun protocolVersionCheck(refusals: VersionRefusals): RouteScopedPlugin<Unit> =
    createRouteScopedPlugin("ProtocolVersionCheck") {
        onCall { call ->
            val version = call.headerProtocolVersion()
            val compatibility = version?.let(SupportedProtocolVersions::compatibilityOf)
            if (compatibility != ProtocolCompatibility.SUPPORTED) {
                if (version != null && compatibility != null) {
                    val token = call.request.headers[HttpHeaders.Authorization]?.let(::bearerToken)
                    storage { refusals.note(token, version, compatibility) }
                }
                call.respondRefusal(
                    SyncErrorCode.PROTOCOL_VERSION_UNSUPPORTED,
                    message = "Protocol version ${version ?: "missing"}",
                    supportedVersions = SupportedProtocolVersions,
                )
            }
        }
    }

/** The protocol version the app calls with, which [protocolVersionCheck] has made sure this server speaks. */
internal val ApplicationCall.protocolVersion: Int
    get() = checkNotNull(headerProtocolVersion())

private fun ApplicationCall.headerProtocolVersion(): Int? =
    request.headers[SyncHttp.PROTOCOL_VERSION_HEADER]?.trim()?.toIntOrNull()
