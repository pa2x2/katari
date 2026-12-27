package app.katari.sync.server.web.page.localsource.several

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.actions
import app.katari.sync.server.web.page.localsource.LocalSourceDevice
import app.katari.sync.server.web.page.localsource.chipsField
import app.katari.sync.server.web.page.localsource.closeButton
import app.katari.sync.server.web.page.localsource.editor.languageOptions
import app.katari.sync.server.web.page.localsource.editor.statusOptions
import app.katari.sync.server.web.page.localsource.fieldPair
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.libraryChoice
import app.katari.sync.server.web.page.localsource.selectField
import app.katari.sync.server.web.page.localsource.textField
import app.katari.sync.server.web.page.submitButton
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.button
import kotlinx.html.dialog
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.span

/** What can be done with the titles that are selected in the list. Its script is `resources/web/titles/selection.js`. */
internal fun FlowContent.severalTitlesBar(devices: List<LocalSourceDevice>) {
    div("title-selection") {
        id = "title-selection"
        isHidden = true
        span {
            id = "selected-count"
            role = "status"
        }
        barButton("select-all-titles", "All", ButtonStyle.Text, icon = null)
        if (devices.any { it.takesTitles }) barButton("add-several", "Add to library on…", ButtonStyle.Text, "add")
        barButton("edit-several", "Edit details…", ButtonStyle.Text, "edit")
        barButton("delete-several", "Delete…", ButtonStyle.DangerText, "delete")
        closeButton("clear-titles", "Select none")
    }
}

/** The dialogs the bar's buttons open, but for the one before titles are deleted, which depends on which they are. */
internal fun FlowContent.severalTitlesDialogs(devices: List<LocalSourceDevice>) {
    if (devices.any { it.takesTitles }) {
        formDialog("several-library") { libraryChoice(devices) }
    }
    formDialog("several-details") {
        p("lede") { +"What you leave empty stays as it is on each." }
        textField("several-author", "Author")
        chipsField("several-genre", "Add genres")
        fieldPair {
            selectField("several-status", "Status") { statusOptions(none = NO_CHANGE) }
            selectField("several-language", "Language") { languageOptions(none = NO_CHANGE) }
        }
    }
}

private fun FlowContent.formDialog(id: String, fields: FlowContent.() -> Unit) {
    dialog("dialog") {
        this.id = id
        attributes["aria-labelledby"] = "$id-heading"
        h2 { this.id = "$id-heading" }
        form {
            attributes["autocomplete"] = "off"
            fields()
            actions {
                button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                    attributes["data-closes"] = ""
                    +"Cancel"
                }
                submitButton("", ButtonStyle.Filled)
            }
        }
    }
}

/** On phones [icon] stands for its [label]. */
private fun FlowContent.barButton(id: String, label: String, style: ButtonStyle, icon: String?) {
    button(type = ButtonType.button, classes = style.classes) {
        this.id = id
        if (icon != null) attributes["title"] = label.removeSuffix("…")
        icon?.let { icon(it) }
        span { +label }
    }
}

private const val NO_CHANGE = "No change"
