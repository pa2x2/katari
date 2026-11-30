package app.katari.sync.server.http

import app.katari.sync.protocol.error.SyncErrorCode
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.protocol.version.ProtocolVersionRange
import app.katari.sync.protocol.version.SyncProtocolVersion
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.util.logging.KtorSimpleLogger
import java.util.concurrent.ConcurrentHashMap

/** The protocol versions this server speaks; raising the oldest drops apps that have not updated. */
internal val SupportedProtocolVersions = ProtocolVersionRange(oldest = 1, newest = SyncProtocolVersion.CURRENT)

private val log = KtorSimpleLogger("app.katari.sync.server.http")

/**
 * The refused versions already logged, so a device retrying every few minutes doesn't fill the log; bounded, since any
 * client can send any number.
 */
private val loggedRefusals: MutableSet<Int> = ConcurrentHashMap.newKeySet()
private const val MAX_LOGGED_REFUSALS = 20

/**
 * Refuses calls from an app whose protocol version this server does not speak, or that sends none. The first refusal
 * of each version is logged with what to update, since the person running the server otherwise only hears of it from
 * the people whose devices stopped syncing.
 */
internal val ProtocolVersionCheck = createRouteScopedPlugin("ProtocolVersionCheck") {
    onCall { call ->
        val version = call.request.headers[SyncHttp.PROTOCOL_VERSION_HEADER]?.trim()?.toIntOrNull()
        val compatibility = version?.let(SupportedProtocolVersions::compatibilityOf)
        if (compatibility != ProtocolCompatibility.SUPPORTED) {
            if (version != null && compatibility != null) logRefusal(version, compatibility)
            call.respondRefusal(
                SyncErrorCode.PROTOCOL_VERSION_UNSUPPORTED,
                message = "Protocol version ${version ?: "missing"}",
                supportedVersions = SupportedProtocolVersions,
            )
        }
    }
}

private fun logRefusal(version: Int, compatibility: ProtocolCompatibility) {
    if (loggedRefusals.size >= MAX_LOGGED_REFUSALS || !loggedRefusals.add(version)) return
    val update = if (compatibility == ProtocolCompatibility.SERVER_TOO_OLD) "the server" else "Katari on that device"
    log.warn(
        "Refused a device that speaks sync protocol $version; this server speaks " +
            "${SupportedProtocolVersions.oldest} to ${SupportedProtocolVersions.newest}. Update $update.",
    )
}
