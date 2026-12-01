package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import kotlinx.html.FlowContent

/**
 * An account in one line, as its page's summary and as its row on a phone: "3 devices · last sync 2 minutes ago ·
 * 2.3 GB stored", or "No devices · never synced · nothing stored" for one that hasn't synced yet.
 */
internal fun FlowContent.accountSummaryLine(account: AccountSummary, nowMillis: Long) {
    +if (account.devices == 0L) "No devices · " else "${plural(account.devices, "device")} · "
    account.lastSeenMillis?.let {
        +"last sync "
        syncTime(it, nowMillis)
    } ?: +"never synced"
    +if (account.storedBytes == 0L) " · nothing stored" else " · ${byteSizeText(account.storedBytes)} stored"
}
