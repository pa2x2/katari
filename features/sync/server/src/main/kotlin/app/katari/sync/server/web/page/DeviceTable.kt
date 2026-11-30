package app.katari.sync.server.web.page

import app.katari.sync.protocol.device.LinkedDevice
import kotlinx.html.FlowContent
import kotlinx.html.ThScope
import kotlinx.html.a
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.tr
import kotlin.time.Duration.Companion.days

/**
 * An account's linked devices, each with Remove when [removalPath] gives where to confirm removing it. A connected
 * device says so as the app does (D011); one silent for longer than [INACTIVE_AFTER] is dimmed and tagged, as one that
 * may no longer be in use.
 */
internal fun FlowContent.deviceTable(
    devices: List<LinkedDevice>,
    nowMillis: Long,
    emptyText: String,
    removalPath: ((LinkedDevice) -> String)? = null,
) {
    if (devices.isEmpty()) {
        p("sub empty") { +emptyText }
        return
    }
    table("list devices") {
        thead {
            tr {
                th(ThScope.col) { +"Device" }
                th(ThScope.col) { +"App" }
                th(ThScope.col) { +"Last sync" }
                if (removalPath != null) th(ThScope.col) { span("hidden-label") { +"Remove" } }
            }
        }
        tbody {
            devices.forEach { device ->
                val isInactive = device.isInactive(nowMillis)
                tr(if (isInactive) "inactive" else null) {
                    td("name") {
                        +device.description.name
                        if (device.backupsOnly) span("tag muted") { +"backups only" }
                        if (isInactive) span("tag muted") { +"inactive" }
                    }
                    td {
                        attributes["data-label"] = "App"
                        +device.appText
                    }
                    td {
                        attributes["data-label"] = "Last sync"
                        lastSync(device, nowMillis)
                    }
                    removalPath?.let { path ->
                        td("row-action") {
                            a(href = path(device), classes = ButtonStyle.DangerText.classes) {
                                attributes["aria-label"] = "Remove ${device.description.name}"
                                +"Remove"
                            }
                        }
                    }
                }
            }
        }
    }
}

/** When [device] last synced, or that it is connected now, as the app's device list says it. */
internal fun FlowContent.lastSync(device: LinkedDevice, nowMillis: Long) {
    if (device.connected) +"Connected now" else syncTime(device.lastSeenMillis, nowMillis)
}

internal val LinkedDevice.appText: String
    get() = "${description.platform} · ${description.appVersion}"

private fun LinkedDevice.isInactive(nowMillis: Long): Boolean =
    !connected && nowMillis - lastSeenMillis > INACTIVE_AFTER.inWholeMilliseconds

private val INACTIVE_AFTER = 30.days
