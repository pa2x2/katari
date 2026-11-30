package app.katari.sync.server.web.page

import app.katari.sync.protocol.link.LinkCodeLink
import app.katari.sync.server.device.AccountDevices
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.li
import kotlinx.html.ol
import kotlinx.html.p

internal val LINK_CODE_LIFETIME_TEXT = "${AccountDevices.LINK_CODE_LIFETIME.inWholeMinutes} minutes"

/**
 * How a device joins the signed-in account (D001): the server's [address] as this browser reached it, and a link code
 * made on request, for someone with no linked device to show one, such as the admin after setting the server up or
 * someone whose only device broke.
 */
internal fun FlowContent.connectDeviceCard(address: String, formToken: String) {
    div("card") {
        h2 { +"Connect a device" }
        p("sub") {
            +"In Katari, open Settings → Sync and scan or enter a code, or sign in with this address and your password."
        }
        setting("Server address", address) {
            copyStatus()
            copyButton("Copy", text = address)
        }
        setting("Code for a device", "Good once, for $LINK_CODE_LIFETIME_TEXT. Anyone with it joins your account.") {
            postForm(ACCOUNT_DEVICE_CODE_PATH, formToken) { submitButton("Show a code", ButtonStyle.Filled) }
        }
    }
}

/** A link code for the signed-in [username]'s own device, as [linkCodeWays] shows it. */
internal suspend fun ApplicationCall.respondDeviceCode(
    username: String,
    code: String,
    address: String,
    formToken: String,
) {
    respondPage("Connect a device", section = PageSection.MyAccount) {
        centreCard(wide = true) {
            h1 { +"Connect a device" }
            p("lede") { +"This code joins one device to $username. It works once, for $LINK_CODE_LIFETIME_TEXT." }
            linkCodeWays(username, code, address)
            actions {
                copyStatus()
                postForm(ACCOUNT_DEVICE_CODE_PATH, formToken) { submitButton("New code", ButtonStyle.Text) }
                linkButton("Done", "/", ButtonStyle.Filled)
            }
        }
    }
}

/**
 * A link code for [username]'s account, shown only in the answer that made it, as a device's Link a device shows its
 * own: as a QR code of the server's [address] and the code that the app's scanner or a camera app opens, or typed in.
 */
internal fun FlowContent.linkCodeWays(username: String, code: String, address: String) {
    div("ways") {
        div("way") {
            h2 { +"Scan it on a phone" }
            ol("steps") {
                li { inKatariOpen("Settings → Sync") }
                li { choose("Scan a code") }
            }
            qrCode(
                LinkCodeLink(
                    address,
                    code,
                    accountName = username,
                    fromDevice = null,
                    fromWebPage = true,
                ).encode(),
                label = "QR code of the server address and code",
            )
        }
        div("way") {
            h2 { +"Or type it in" }
            ol("steps") {
                li { inKatariOpen("Settings → Sync → Enter a code") }
                li { +"Type these" }
            }
            p("lbl") { +"Server address" }
            copyableValue(address)
            p("lbl") { +"Code" }
            copyableValue(code, large = true)
        }
    }
}
