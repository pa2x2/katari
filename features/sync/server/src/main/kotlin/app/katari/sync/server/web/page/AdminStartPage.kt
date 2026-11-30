package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.device.VersionRefusedDevice
import app.katari.sync.server.invite.PendingInvite
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.ThScope
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.span
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.tr

/**
 * The admin's start page: the server at a glance, devices it [refused] for their app's version, every account and the
 * [invites] waiting to be used, and while the admin's own account has no device, how to connect one through the
 * server's [address] as this browser reached it.
 */
internal suspend fun ApplicationCall.respondAdminStart(
    accounts: List<AccountSummary>,
    refused: List<VersionRefusedDevice>,
    invites: List<PendingInvite>,
    address: String,
    nowMillis: Long,
) {
    val visitor = visitor
    val me = checkNotNull(visitor.account)
    respondPage("Accounts", section = PageSection.Accounts) {
        notice(this@respondAdminStart)
        versionRefusalNotices(refused, nowMillis)
        div("page-head") {
            h1 { +"Accounts" }
            div("card-actions") {
                linkButton("Add account", NEW_ACCOUNT_PATH, ButtonStyle.Outlined)
                linkButton("Invite", NEW_INVITE_PATH, ButtonStyle.Filled)
            }
        }
        if (accounts.firstOrNull { it.id == me.id }?.devices == 0L) connectDeviceCard(address, visitor.formToken)
        div("stats") {
            stat("Storage", byteSizeText(accounts.sumOf { it.storedBytes }))
            stat("Accounts", accounts.size.toString())
            stat("Devices", accounts.sumOf { it.devices }.toString())
        }
        div("card") {
            // On a phone each row is the name and its summary line, and the whole row opens the account.
            table("list accounts") {
                thead {
                    tr {
                        th(ThScope.col) { +"Account" }
                        th(ThScope.col, "num") { +"Devices" }
                        th(ThScope.col, "time") { +"Last sync" }
                        th(ThScope.col, "num") { +"Storage" }
                    }
                }
                tbody {
                    accounts.forEach { account ->
                        val isYou = account.id == me.id
                        tr(if (account.isDisabled) "disabled" else null) {
                            td("name") {
                                // An admin manages their own account where everyone does: My account.
                                a(href = if (isYou) ACCOUNT_PATH else managedAccountPath(account.id)) {
                                    +account.username
                                }
                                accountTags(account.isAdmin, account.isDisabled, isYou)
                                div("summary") { accountSummaryLine(account, nowMillis) }
                            }
                            td("num") { +account.devices.toString() }
                            td("time") { account.lastSeenMillis?.let { syncTime(it, nowMillis) } ?: +"never" }
                            td("num") { +byteSizeText(account.storedBytes) }
                        }
                    }
                }
            }
        }
        pendingInvitesCard(invites, nowMillis, visitor.formToken)
    }
}

private fun FlowContent.stat(label: String, value: String) {
    div("stat") {
        span("sub") { +label }
        b { +value }
    }
}

internal fun FlowContent.accountTags(isAdmin: Boolean, isDisabled: Boolean, isYou: Boolean) {
    if (isAdmin) span("tag") { +"admin" }
    if (isDisabled) span("tag muted") { +"disabled" }
    if (isYou) span("tag muted") { +"you" }
}
