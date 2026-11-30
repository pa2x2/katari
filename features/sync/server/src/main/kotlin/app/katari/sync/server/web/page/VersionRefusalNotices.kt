package app.katari.sync.server.web.page

import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.server.device.VersionRefusedDevice
import app.katari.sync.server.http.SupportedProtocolVersions
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.role

/**
 * The devices this server refused for their app's sync protocol in the last week and that haven't synced since
 * (D017), on the admin's Accounts page: those newer than the server wait for the server's update, older ones for
 * Katari's on the device.
 */
internal fun FlowContent.versionRefusalNotices(devices: List<VersionRefusedDevice>, nowMillis: Long) {
    val (newer, older) = devices.partition {
        SupportedProtocolVersions.compatibilityOf(it.protocol) == ProtocolCompatibility.SERVER_TOO_OLD
    }
    if (newer.isNotEmpty()) {
        refusalNotice(newer, "newer than this server", nowMillis) {
            +" "
            a(href = SERVER_UPDATE_GUIDE_URL, target = "_blank") { +"How to update the server" }
        }
    }
    if (older.isNotEmpty()) {
        refusalNotice(older, "too old for this server", nowMillis) {
            val them = if (older.size == 1) "it" else "them"
            +" Updating Katari on $them lets $them sync again."
        }
    }
}

/** [devices] come most recently refused first. */
private fun FlowContent.refusalNotice(
    devices: List<VersionRefusedDevice>,
    reason: String,
    nowMillis: Long,
    then: FlowContent.() -> Unit,
) {
    div("warning") {
        role = "status"
        val whose = if (devices.size == 1) "its" else "their"
        b { +"${plural(devices.size.toLong(), "device")} can't sync: $whose Katari is $reason." }
        val names = devices.map { "${it.username}'s ${it.name}" }
        +" ${if (names.size == 1) names.single() else names.dropLast(1).joinToString() + " and " + names.last()}, "
        +"last tried "
        syncTime(devices.first().refusedAtMillis, nowMillis)
        +"."
        then()
    }
}
