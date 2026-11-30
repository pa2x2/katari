package app.katari.sync.server.web.page

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.device.LinkedDevices
import app.katari.sync.server.account.AccountStorage
import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.web.page.activity.activityCard
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.p

/**
 * Everyone's own page: what they store, connecting a device through the server's [address] as this browser reached
 * it, their devices, their backups, their password, wiping what they synced and deleting the account, which the only enabled admin
 * ([isLastEnabledAdmin]) can't.
 */
internal suspend fun ApplicationCall.respondOwnAccount(
    account: AccountSummary,
    storage: AccountStorage,
    devices: LinkedDevices,
    backups: List<AccountBackup>,
    isLastEnabledAdmin: Boolean,
    address: String,
    nowMillis: Long,
) {
    val token = visitor.formToken
    respondPage("My account", section = PageSection.MyAccount) {
        notice(this@respondOwnAccount)
        div("title") {
            h1 { +account.username }
            accountTags(account.isAdmin, isDisabled = false, isYou = false)
        }
        p("lede") { accountSummaryLine(account, nowMillis) }
        storageCard(storage)
        connectDeviceCard(address, token)
        div("card") {
            h2 { +"Devices" }
            deviceTable(
                devices.devices,
                nowMillis,
                emptyText = "No devices are linked. Sign in from Katari under Settings → Sync.",
                removalPath = { ownDeviceRemovalPath(it.id.value) },
            )
        }
        backupsCard(backups, token)
        activityCard(ACCOUNT_ACTIVITY_PATH)
        div("card") {
            setting("Password", "Your web sign-ins end when it changes; your devices keep syncing.") {
                linkButton("Change password", ACCOUNT_PASSWORD_PATH, ButtonStyle.Outlined)
            }
        }
        div("card") {
            h2 { +"Danger zone" }
            setting(
                "Delete my synced data",
                "Wipe this account's synced data on the server and remove every device. They keep what they hold, " +
                    "and the backups stay.",
            ) {
                linkButton("Delete my synced data", ACCOUNT_SYNCED_DATA_PATH, ButtonStyle.Danger)
            }
            if (isLastEnabledAdmin) {
                setting(
                    "Delete my account",
                    "You're the only admin of this server. Make another account an admin before deleting yours.",
                ) {}
            } else {
                setting(
                    "Delete my account",
                    "Remove the account and everything it synced. Your devices keep what they hold.",
                ) {
                    linkButton("Delete my account", ACCOUNT_DELETE_PATH, ButtonStyle.Danger)
                }
            }
        }
    }
}
