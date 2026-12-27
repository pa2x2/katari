package app.katari.sync.server.web.page.localsource.editor

import app.katari.core.common.entry.EntryStatus
import app.katari.localtitle.details.inDetails
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.localsource.ORDERED_TYPES
import app.katari.sync.server.web.page.localsource.chipsField
import app.katari.sync.server.web.page.localsource.fieldPair
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.longTextField
import app.katari.sync.server.web.page.localsource.selectField
import app.katari.sync.server.web.page.localsource.switchField
import app.katari.sync.server.web.page.localsource.textField
import app.katari.sync.server.web.page.localsource.typeIcon
import app.katari.sync.server.web.page.localsource.typeName
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.SELECT
import kotlinx.html.button
import kotlinx.html.details
import kotlinx.html.dialog
import kotlinx.html.div
import kotlinx.html.fieldSet
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.legend
import kotlinx.html.option
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.span
import kotlinx.html.summary
import kotlinx.html.tabIndex

/**
 * What a title says about itself, filled in by `editor/details.js`. What a new one is can still be chosen. [catalogs] is
 * what titles of each type can be looked up on.
 */
internal fun FlowContent.titleDetailsDialog(isNew: Boolean, catalogs: Map<EntryType, String>) {
    dialog("dialog details-dialog") {
        id = "details"
        attributes["aria-labelledby"] = "details-heading"
        div("dialog-head") {
            h2 {
                id = "details-heading"
                tabIndex = "-1"
                // What is filled in already is read first
                attributes["autofocus"] = ""
                +"Details"
            }
            if (catalogs.isNotEmpty()) {
                button(type = ButtonType.button, classes = "${ButtonStyle.Outlined.classes} with-icon") {
                    id = "look-up"
                    catalogs.forEach { (type, name) -> attributes["data-${type.name.lowercase()}"] = name }
                    isHidden = true
                    icon("search")
                    +"Look it up"
                }
            }
        }
        if (isNew) typeChoice()
        div("pictures") {
            picture("cover", "Cover…")
            picture("background", "Background…")
        }
        textField("title", "Title", problemId = "title-problem")
        p("field-error") {
            id = "title-problem"
            role = "alert"
            isHidden = true
        }
        fieldPair {
            textField("author", "Author")
            selectField("status", "Status") { statusOptions() }
        }
        chipsField("genre", "Genres")
        longTextField("description", "Description")
        details("more-details") {
            id = "more-details"
            summary { +"More details" }
            chipsField("alternativeTitles", "Other titles")
            fieldPair {
                textField("artist", "Artist")
                selectField("language", "Language") { languageOptions() }
            }
            div {
                id = "reading-mode-field"
                selectField("readingMode", "Reading mode") { readingModeOptions() }
            }
            switchField("singleChapter", "Single title", about = "Opens straight away, with no list of chapters")
        }
        div("actions") {
            button(type = ButtonType.button, classes = ButtonStyle.Filled.classes) {
                id = "details-done"
                +"Done"
            }
        }
    }
}

/** Every status a title can have, with [none] first where not choosing one is something else than not knowing it. */
internal fun SELECT.statusOptions(none: String? = null) {
    none?.let {
        option {
            value = ""
            +it
        }
    }
    EntryStatus.entries.forEach { status ->
        option {
            value = status.inDetails
            +status.inDetails.replaceFirstChar(Char::titlecase)
        }
    }
}

/** `editor/details.js` names the modes as the reader of the title's type does. */
private fun SELECT.readingModeOptions() {
    option {
        value = ""
        +"As set in Katari"
    }
    EntryReadingMode.entries.forEach { mode ->
        option {
            value = mode.inDetails
            attributes["data-manga"] = mode.inDetails.replaceFirstChar(Char::titlecase)
            attributes["data-book"] = mode.inBookReader
        }
    }
}

/** What the book reader calls it. */
private val EntryReadingMode.inBookReader: String
    get() = when (this) {
        EntryReadingMode.RIGHT_TO_LEFT -> "Paged (right to left)"
        EntryReadingMode.LEFT_TO_RIGHT -> "Paged (left to right)"
        EntryReadingMode.LONG_STRIP -> "Continuous scrolling"
    }

private fun FlowContent.picture(id: String, label: String) {
    div("picture $id") {
        this.id = id
        button(type = ButtonType.button, classes = "bt") { +label }
    }
}

private fun FlowContent.typeChoice() {
    fieldSet("segments") {
        id = "type"
        legend("hidden-label") { +"What the title is" }
        ORDERED_TYPES.forEach { type ->
            label {
                input(InputType.radio, name = "type") {
                    value = type.name
                    attributes["autocomplete"] = "off"
                }
                icon(typeIcon(type))
                span { +typeName(type) }
            }
        }
    }
}
