package app.katari.sync.server.web.page

import app.katari.sync.protocol.link.InviteLink
import io.ktor.server.application.ApplicationCall
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.code
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.id
import kotlinx.html.p

/**
 * The address an invite is sent as (D005): an ordinary https link chat apps make clickable, opening [respondJoinPage].
 * The code rides in the fragment, which browsers never send, so it stays out of the server's and any proxy's logs.
 */
internal fun joinLink(address: String, code: String): String = "$address$JOIN_PATH#$code"

/**
 * Where an invite link lands: Open in Katari, which hands the `katari-sync:` link to the app, the code to type, and
 * where to get Katari. The script reads the code from the fragment and fills it in; the link's [InviteLink] is written
 * here with [CODE_SLOT] in place of the code, which it replaces, since the code never reaches the server.
 */
internal suspend fun ApplicationCall.respondJoinPage(address: String) {
    respondPage("You're invited") {
        centreCard {
            h1 { +"You're invited" }
            p("lede") {
                +"to Katari sync on "
                b { +address }
                +". Opening this in Katari lets you choose your username and password."
            }
            div {
                id = "join"
                attributes["hidden"] = "hidden"
                attributes["data-link"] = InviteLink(address, CODE_SLOT).encode()
                attributes["data-slot"] = CODE_SLOT
                actions { a(classes = ButtonStyle.Filled.classes) { +"Open in Katari" } }
                p("lbl") { +"Or type the code under Settings → Sync → Enter a code" }
                div("value") { code("large") {} }
            }
            p("hint") {
                +"Don't have Katari yet? Get it from "
                a(href = WEBSITE_URL) { +"the Katari website" }
                +"."
            }
        }
    }
}

// Has I and O, which codes never contain, so no code holds it.
private const val CODE_SLOT = "INVITECODE"
