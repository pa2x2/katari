package app.katari.sync.server.web.page

import app.katari.sync.server.invite.Invites
import app.katari.sync.server.invite.PendingInvite
import kotlinx.html.FlowContent
import kotlinx.html.ThScope
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.span
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.tr
import kotlin.time.Duration.Companion.milliseconds

/**
 * The invites waiting to be used (D003), by who they are for, when they were made and when they expire, each with
 * Cancel for a code sent to the wrong person. Their codes aren't kept, so they aren't shown again.
 */
internal fun FlowContent.pendingInvitesCard(invites: List<PendingInvite>, nowMillis: Long, formToken: String) {
    if (invites.isEmpty()) return
    div("card") {
        h2 { +"Invites" }
        table("list") {
            thead {
                tr {
                    th(ThScope.col) { +"For" }
                    th(ThScope.col, "time") { +"Made" }
                    th(ThScope.col, "time") { +"Expires" }
                    th(ThScope.col) { span("hidden-label") { +"Cancel" } }
                }
            }
            tbody {
                invites.forEach { invite ->
                    tr {
                        td("name") { invite.note?.let { +it } ?: span("sub") { +"No note" } }
                        td("time") {
                            syncTime(invite.expiresAtMillis - Invites.LIFETIME.inWholeMilliseconds, nowMillis)
                        }
                        td("time") { +timeUntil(invite.expiresAtMillis, nowMillis) }
                        td("row-action") {
                            postForm(inviteCancelPath(invite.id), formToken) {
                                submitButton(
                                    "Cancel",
                                    ButtonStyle.DangerText,
                                    accessibleLabel =
                                    "Cancel the invite " + (invite.note?.let { "for $it" } ?: "with no note"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun timeUntil(atMillis: Long, nowMillis: Long): String {
    val left = (atMillis - nowMillis).coerceAtLeast(0).milliseconds
    return when {
        left.inWholeHours >= 1 -> "in " + plural(left.inWholeHours, "hour")
        left.inWholeMinutes >= 1 -> "in " + plural(left.inWholeMinutes, "minute")
        else -> "in under a minute"
    }
}
