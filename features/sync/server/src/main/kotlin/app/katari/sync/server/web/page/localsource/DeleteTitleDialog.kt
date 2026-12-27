package app.katari.sync.server.web.page.localsource

import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.server.localtitle.ListedLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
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
import kotlinx.html.form
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.ul

/** Set by the checkbox that also deletes the files people put on their devices. */
internal const val OWN_FILES_FIELD = "own_files"

private fun dialogId(title: ListedLocalTitle) = "delete-title-${title.key}"

/** Opens [deleteTitleDialog], from anywhere on the page. */
internal fun FlowContent.deleteTitleOpener(title: ListedLocalTitle) {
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
    title: ListedLocalTitle,
    devices: List<LocalSourceDevice>,
    formToken: String,
    pagePath: String,
) = dialog(dialogId(title), heading = "Delete “${title.name}” from the server?") {
    postForm(deleteLocalTitlePath(title.key), formToken) {
        deletion(listOf(title), devices, dialogId(title), pagePath)
    }
}

/** As [deleteTitleDialog] for all of [titles], whose deletion the page's script asks for. */
internal fun FlowContent.deleteSeveralDialog(titles: List<ListedLocalTitle>, devices: List<LocalSourceDevice>) =
    dialog(DELETE_SEVERAL_DIALOG, heading = "Delete ${plural(titles.size.toLong(), "title")} from the server?") {
        form { deletion(titles, devices, DELETE_SEVERAL_DIALOG, pagePath = LOCAL_SOURCE_PATH) }
    }

private const val DELETE_SEVERAL_DIALOG = "delete-several-titles"

private fun FlowContent.deletion(
    titles: List<ListedLocalTitle>,
    devices: List<LocalSourceDevice>,
    dialogId: String,
    pagePath: String,
) {
    val held = devices.mapNotNull { device ->
        val there = titles.mapNotNull { it.holdings[device.linked.id] }
        if (there.isEmpty()) null else device to there.reduce { all, one -> all + one }
    }
    val losing = held.filter { (device, _) -> device.takesTitles }
    val keeping = held.filter { (device, what) -> !device.takesTitles && what.files.count > 0 }
    val hasOwnFiles = losing.any { (_, what) -> what.own.count > 0 }
    val nothingLeft = if (keeping.isEmpty()) "No copy is left. $FINAL" else FINAL
    val stored = titles.map { it.stored }.reduce { all, one -> all + one }
    ul("losses") {
        if (stored.count > 0) loss("On the server", filesText(stored)) { goes() }
        losing.forEach { (device, what) -> losses(device.linked.description.name, what) }
        keeping.forEach { (device, what) ->
            val about = "${filesText(what.files)}. Local source is off there."
            loss(device.linked.description.name, about) { span("stays") { +"Stays there" } }
        }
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
                if (keeping.isEmpty()) span("sub own-stays") { +"Nothing is left anywhere then." }
                span("sub own-goes") { +nothingLeft }
            }
        }
    } else {
        p("sub") { +nothingLeft }
    }
    actions {
        cancelButton(dialogId, pagePath)
        submitButton("Delete", ButtonStyle.DangerFilled, classes = if (hasOwnFiles) "own-stays" else null)
        if (hasOwnFiles) submitButton("Delete everywhere", ButtonStyle.DangerFilled, classes = "own-goes")
    }
}

private operator fun HeldTitle.plus(other: HeldTitle) = HeldTitle(
    inLibrary = inLibrary || other.inLibrary,
    own = own + other.own,
    downloaded = downloaded + other.downloaded,
)

private operator fun HeldFiles.plus(other: HeldFiles) = HeldFiles(count + other.count, bytes + other.bytes)

private const val FINAL = "This can't be undone."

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
