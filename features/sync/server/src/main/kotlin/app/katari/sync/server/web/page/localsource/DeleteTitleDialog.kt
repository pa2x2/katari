package app.katari.sync.server.web.page.localsource

import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.actions
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.cancelButton
import app.katari.sync.server.web.page.dialog
import app.katari.sync.server.web.page.plural
import app.katari.sync.server.web.page.postForm
import app.katari.sync.server.web.page.submitButton
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.UL
import kotlinx.html.b
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.ul

/** Set by the checkbox that also deletes the files people put on their devices. */
internal const val OWN_FILES_FIELD = "own_files"

private fun dialogId(title: StoredLocalTitle) = "delete-title-${title.key}"

/** Opens [deleteTitleDialog], from anywhere on the page. */
internal fun FlowContent.deleteTitleOpener(title: StoredLocalTitle) {
    button(type = ButtonType.button, classes = ButtonStyle.DangerText.classes) {
        attributes["popovertarget"] = dialogId(title)
        +"Delete…"
    }
}

/**
 * Asks before [title] is deleted from the server, as the apps do: what goes from where, and whether the files people
 * put on their [devices] go too, which is off each time.
 */
internal fun FlowContent.deleteTitleDialog(
    title: StoredLocalTitle,
    devices: List<LinkedDevice>,
    formToken: String,
    pagePath: String,
) {
    val held = devices.mapNotNull { device -> title.holdings[device.id]?.let { device.description.name to it } }
    val hasOwnFiles = held.any { (_, what) -> what.own.count > 0 }
    dialog(dialogId(title), heading = "Delete “${title.name}” from the server?") {
        postForm(deleteLocalTitlePath(title.key), formToken) {
            ul("losses") {
                if (title.stored.count > 0) loss("On the server", filesText(title.stored)) { goes() }
                held.forEach { (device, what) -> losses(device, what) }
            }
            if (hasOwnFiles) {
                label("check") {
                    input(InputType.checkBox, name = OWN_FILES_FIELD) {
                        value = "on"
                        // The browser would put back what was chosen before the page was reloaded
                        attributes["autocomplete"] = "off"
                    }
                    span {
                        b { +"Also delete the files devices added" }
                        span("sub own-stays") { +"Nothing is left anywhere then." }
                        span("sub own-goes") { +NOTHING_LEFT }
                    }
                }
            } else {
                p("sub") { +NOTHING_LEFT }
            }
            actions {
                cancelButton(dialogId(title), pagePath)
                submitButton("Delete", ButtonStyle.DangerFilled, classes = if (hasOwnFiles) "own-stays" else null)
                if (hasOwnFiles) submitButton("Delete everywhere", ButtonStyle.DangerFilled, classes = "own-goes")
            }
        }
    }
}

private const val NOTHING_LEFT = "No copy is left. This can't be undone."

private fun UL.losses(device: String, held: HeldTitle) {
    if (held.own.count > 0) {
        loss(device, "${plural(held.own.count.toLong(), "file")} it added, ${byteSizeText(held.own.bytes)}") {
            span("stays own-stays") { +"Stays there" }
            span("goes own-goes") { +"Deleted" }
        }
    }
    if (held.downloaded.count > 0) {
        loss(
            device,
            "${plural(held.downloaded.count.toLong(), "downloaded file")}, ${byteSizeText(held.downloaded.bytes)}",
        ) { goes() }
    }
    if (held.own.count == 0 && held.downloaded.count == 0) {
        loss(device, "In library") { span("goes") { +"Taken out" } }
    }
}

private fun UL.loss(place: String, what: String, outcome: FlowContent.() -> Unit) {
    li {
        div {
            b { +place }
            p("sub") { +what }
        }
        outcome()
    }
}

private fun FlowContent.goes() = span("goes") { +"Deleted" }
