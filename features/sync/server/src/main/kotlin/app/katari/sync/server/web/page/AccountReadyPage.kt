package app.katari.sync.server.web.page

import io.ktor.server.application.ApplicationCall
import kotlinx.html.b
import kotlinx.html.h1
import kotlinx.html.p

/**
 * What the admin hands over after adding [username]'s account (D002): a link code for the person's first device, made
 * with the account and shown only here, since the admin may not make codes for others' accounts later, and the way in
 * with the password the admin set, which isn't shown again.
 */
internal suspend fun ApplicationCall.respondAccountReady(username: String, code: String, address: String) {
    respondPage("Account ready", section = PageSection.Accounts) {
        centreCard(wide = true) {
            h1 { +"$username is ready" }
            p("lede") {
                +"Give this to $username. The code joins their first device and works once, "
                +"for $LINK_CODE_LIFETIME_TEXT. "
                +"After that, they sign in with the address, the username "
                b { +username }
                +" and the password you set."
            }
            linkCodeWays(username, code, address)
            actions {
                copyStatus()
                linkButton("Done", "/", ButtonStyle.Filled)
            }
        }
    }
}
