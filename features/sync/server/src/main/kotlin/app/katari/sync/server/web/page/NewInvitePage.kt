package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

/** Asks who an invite is for before making its code (D003), which the Invites card then shows it by. */
internal suspend fun ApplicationCall.respondNewInvitePage() {
    val token = visitor.formToken
    respondPage("Invite someone", section = PageSection.Accounts) {
        centreCard {
            h1 { +"Invite someone" }
            p("lede") { +"The code works once, for 1 day. They choose their own username and password." }
            postForm(INVITES_PATH, token) {
                field(
                    "Who is it for? (optional)",
                    "note",
                    autocomplete = "off",
                    rules = FieldRules.InviteNote,
                    required = false,
                )
                actions {
                    linkButton("Cancel", "/", ButtonStyle.Text)
                    submitButton("Make invite", ButtonStyle.Filled)
                }
            }
        }
    }
}
