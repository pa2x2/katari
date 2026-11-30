package app.katari.sync.server.web.page

import app.katari.sync.protocol.link.ResetLink
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.li
import kotlinx.html.ol
import kotlinx.html.p

/** Asks before making [username] a reset code (D009), saying that nothing changes until they use it. */
internal suspend fun ApplicationCall.respondResetPasswordPage(accountId: Long, username: String) {
    val token = visitor.formToken
    respondPage("Reset password", section = PageSection.Accounts) {
        centreCard {
            h1 { +"Reset $username's password?" }
            p("lede") {
                +"You get a one-time code to give $username. With it they choose a new password in Katari or here. "
                +"Until then their password still works, and their devices keep syncing either way."
            }
            postForm(managedAccountActionPath(accountId, ManagedAccountAction.ResetPassword), token) {
                actions {
                    linkButton("Cancel", managedAccountPath(accountId), ButtonStyle.Text)
                    submitButton("Make a reset code", ButtonStyle.Filled)
                }
            }
        }
    }
}

/**
 * [username]'s reset code, shown only in the answer that made it: the server keeps only its hash. With the server's
 * [address], as the app needs both: as a QR code of the two that opens choosing a new password, or typed in the app or
 * on this page's sign-in.
 */
internal suspend fun ApplicationCall.respondResetCodeReady(
    accountId: Long,
    username: String,
    code: String,
    address: String,
) {
    respondPage("Reset code", section = PageSection.Accounts) {
        centreCard(wide = true) {
            h1 { +"Reset code for $username" }
            p("lede") { +"Give it to $username. It works once, for 1 day." }
            div("ways") {
                div("way") {
                    h2 { +"Scan it on their phone" }
                    ol("steps") {
                        li { inKatariOpen("Settings → Sync") }
                        li { choose("Scan a code") }
                    }
                    qrCode(ResetLink(address, code).encode(), label = "QR code of the server address and reset code")
                }
                div("way") {
                    h2 { +"Or type it in" }
                    ol("steps") {
                        li {
                            inKatariOpen("Settings → Sync → Enter a code")
                            +", or on this page's sign-in choose "
                            b { +"Forgot your password?" }
                        }
                        li { +"Type these, then choose a new password" }
                    }
                    p("lbl") { +"Server address" }
                    copyableValue(address)
                    p("lbl") { +"Reset code" }
                    copyableValue(code, large = true)
                }
            }
            actions {
                copyStatus()
                copyButton("Copy both", text = "Server address: $address\nReset code: $code", classes = "bt t lead")
                linkButton("Done", managedAccountPath(accountId), ButtonStyle.Filled)
            }
        }
    }
}
