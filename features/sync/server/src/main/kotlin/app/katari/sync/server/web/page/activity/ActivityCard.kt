package app.katari.sync.server.web.page.activity

import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.setting
import kotlinx.html.FlowContent
import kotlinx.html.div

/** The row on an account's page that opens its Activity page at [path]. */
internal fun FlowContent.activityCard(path: String) {
    div("card") {
        setting(
            "Activity",
            "When each device synced and what it sent and received, by the hour, for the last " +
                "${AccountActivity.KEPT_FOR.inWholeDays} days.",
        ) {
            linkButton("See activity", path, ButtonStyle.Outlined)
        }
    }
}
