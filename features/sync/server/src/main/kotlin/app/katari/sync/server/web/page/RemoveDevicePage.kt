package app.katari.sync.server.web.page

import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

/**
 * Asks before removing [device] (D011), naming its app and last sync so two devices with near-identical names can be
 * told apart. The form posts to [removePath]; Cancel goes back to [backPath].
 */
internal suspend fun ApplicationCall.respondRemoveDevicePage(
    device: LinkedDevice,
    nowMillis: Long,
    removePath: String,
    backPath: String,
    section: PageSection,
) {
    val token = visitor.formToken
    respondPage("Remove device", section = section) {
        centreCard {
            h1 { +"Remove ${device.description.name}?" }
            p("lede") {
                +"${device.appText} · "
                if (device.connected) {
                    +"connected now"
                } else {
                    +"last sync "
                    syncTime(device.lastSeenMillis, nowMillis)
                }
                +". It stops syncing and keeps everything it holds; to sync again it has to be linked again."
            }
            postForm(removePath, token) {
                actions {
                    linkButton("Cancel", backPath, ButtonStyle.Text)
                    submitButton("Remove device", ButtonStyle.DangerFilled)
                }
            }
        }
    }
}
