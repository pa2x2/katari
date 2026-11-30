package app.katari.sync.server.web.page

import app.katari.sync.protocol.device.LinkedDevice
import kotlinx.html.FlowContent

/** Where removing one of a page's devices posts, and the page itself, for a [removeDeviceDialog]. */
internal class DeviceRemoval(val path: (LinkedDevice) -> String, val pagePath: String, val formToken: String)

/**
 * Asks before removing [device] (D011), naming its app and last sync so two devices with near-identical names can be
 * told apart.
 */
internal fun FlowContent.removeDeviceDialog(device: LinkedDevice, nowMillis: Long, removal: DeviceRemoval) {
    val name = device.description.name
    confirmDialog(
        id = "remove-device-${device.id.value}",
        opener = DialogOpener("Remove", ButtonStyle.DangerText, accessibleLabel = "Remove $name"),
        heading = "Remove $name?",
        action = removal.path(device),
        formToken = removal.formToken,
        confirm = "Remove device",
        confirmStyle = ButtonStyle.DangerFilled,
        pagePath = removal.pagePath,
    ) {
        +"${device.appText} · "
        if (device.connected) {
            +"connected now"
        } else {
            +"last sync "
            syncTime(device.lastSeenMillis, nowMillis)
        }
        +". It stops syncing and keeps everything it holds; to sync again it has to be linked again."
    }
}
