package app.katari.sync.server.web.page

import app.katari.sync.protocol.link.InviteLink
import io.ktor.server.application.ApplicationCall
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.li
import kotlinx.html.ol
import kotlinx.html.p

/**
 * The invite's code, shown only in the answer that made it: the server keeps nothing it could show again. The server's
 * [address] goes with it, as the new person's app needs both: as a link to send that opens [respondJoinPage], as a QR
 * code of the two that the app's scanner or a camera app opens, or typed in.
 */
internal suspend fun ApplicationCall.respondInviteReady(code: String, address: String) {
    respondPage("Invite ready", section = PageSection.Accounts) {
        centreCard(wide = true) {
            h1 { +"Invite ready" }
            p("lede") { +"Send the link, or let them scan the code. It works once, until this time tomorrow." }
            div("ways") {
                div("way") {
                    h2 { +"Scan it on their phone" }
                    ol("steps") {
                        li { inKatariOpen("Settings → Sync") }
                        li { choose("Scan a code") }
                    }
                    qrCode(InviteLink(address, code).encode(), label = "QR code of the server address and invite code")
                }
                div("way") {
                    h2 { +"Or type it in" }
                    ol("steps") {
                        li { inKatariOpen("Settings → Sync → Enter a code") }
                        li { +"Type these, then choose a username and password" }
                    }
                    p("lbl") { +"Server address" }
                    copyableValue(address)
                    p("lbl") { +"Invite code" }
                    copyableValue(code, large = true)
                }
            }
            actions {
                copyStatus()
                copyButton("Copy link", text = joinLink(address, code), classes = "bt t lead")
                copyButton("Copy both", text = "Server address: $address\nInvite code: $code")
                linkButton("Done", "/", ButtonStyle.Filled)
            }
        }
    }
}
