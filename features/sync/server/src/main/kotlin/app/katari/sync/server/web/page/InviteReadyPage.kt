package app.katari.sync.server.web.page

import app.katari.sync.protocol.link.InviteLink
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.li
import kotlinx.html.ol
import kotlinx.html.p

/**
 * The invite's code, shown only in the answer that made it: the server keeps nothing it could show again. The server's
 * [address] goes with it, as the new person's app needs both: as a QR code of the two that the app's scanner opens
 * signing up with, or typed in. The app paths name its own labels, so they change with them.
 */
internal suspend fun ApplicationCall.respondInviteReady(code: String, address: String) {
    respondPage("Invite ready", section = PageSection.Accounts) {
        centreCard(wide = true) {
            h1 { +"Invite ready" }
            p("lede") { +"Give this to the person who'll join. It works once, until this time tomorrow." }
            div("ways") {
                div("way") {
                    h2 { +"Scan it on their phone" }
                    ol("steps") {
                        li { inKatariOpen("Settings → Sync") }
                        li { choose("Scan a code from a linked device") }
                    }
                    qrCode(InviteLink(address, code).encode(), label = "QR code of the server address and invite code")
                }
                div("way") {
                    h2 { +"Or type it in" }
                    ol("steps") {
                        li { inKatariOpen("Settings → Sync → Sign in with server address") }
                        li {
                            choose("I have an invite code")
                            +" and type these"
                        }
                    }
                    p("lbl") { +"Server address" }
                    copyableValue(address)
                    p("lbl") { +"Invite code" }
                    copyableValue(code, large = true)
                }
            }
            actions {
                copyButton("Copy both", text = "Server address: $address\nInvite code: $code", classes = "bt t lead")
                copyStatus()
                linkButton("Done", "/", ButtonStyle.Filled)
            }
        }
    }
}

private fun FlowContent.inKatariOpen(path: String) {
    +"In Katari, open "
    b { +path }
}

private fun FlowContent.choose(label: String) {
    +"Choose "
    b { +label }
}
