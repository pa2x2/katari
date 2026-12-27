package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.assetPath
import app.katari.sync.server.web.page.shape
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.HTMLTag
import kotlinx.html.InputType
import kotlinx.html.SELECT
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.select
import kotlinx.html.span
import kotlinx.html.svg
import kotlinx.html.textArea

/** Whether the script has to bring it into view first. */
internal var HTMLTag.isHidden: Boolean
    get() = "hidden" in attributes
    set(value) {
        if (value) attributes["hidden"] = "" else attributes.remove("hidden")
    }

/** Where the icons are, each under its name. */
internal val ICONS_PATH = assetPath("localsource/icons.svg")

internal fun FlowContent.icon(name: String) {
    svg("ic") {
        attributes["aria-hidden"] = "true"
        shape("use", "href" to "$ICONS_PATH#$name")
    }
}

/** The name of the icon that stands for [type]. */
internal fun typeIcon(type: EntryType): String = when (type) {
    EntryType.MANGA -> "comics"
    EntryType.BOOK -> "books"
    EntryType.ANIME -> "anime"
}

/**
 * A labelled text field that the page's script fills and reads by its [id]; [problemId] is the element that says what is
 * wrong with it.
 */
internal fun FlowContent.textField(id: String, label: String, problemId: String? = null) {
    labelled(id, label) {
        input(InputType.text, classes = "in") {
            this.id = id
            attributes["autocomplete"] = "off"
            problemId?.let { attributes["aria-describedby"] = it }
        }
    }
}

internal fun FlowContent.longTextField(id: String, label: String) {
    labelled(id, label) { textArea(rows = "3", classes = "in long") { this.id = id } }
}

internal fun FlowContent.selectField(id: String, label: String, options: SELECT.() -> Unit) {
    labelled(id, label) {
        select("in") {
            this.id = id
            options()
        }
    }
}

/** Several texts, each a chip once it is entered. */
internal fun FlowContent.chipsField(id: String, label: String) {
    labelled(id, label) {
        div("in chips") {
            input(InputType.text) {
                this.id = id
                attributes["autocomplete"] = "off"
                attributes["enterkeyhint"] = "enter"
            }
        }
    }
}

/** What [label] says, on or off; [about] is what that changes. */
internal fun FlowContent.switchField(id: String, label: String, about: String? = null) {
    label("switch-row") {
        this.id = "$id-row"
        span {
            +label
            about?.let { span("sub") { +it } }
        }
        input(InputType.checkBox, classes = "switch") {
            this.id = id
            attributes["role"] = "switch"
            attributes["autocomplete"] = "off"
        }
    }
}

/** Has the page's script ask for files with [picker], one of those [respondLocalSourceView] writes. */
internal fun FlowContent.pickButton(label: String, picker: String, style: ButtonStyle) {
    button(type = ButtonType.button, classes = style.classes) {
        attributes["data-picks"] = picker
        +label
    }
}

/** Two fields beside each other. */
internal fun FlowContent.fieldPair(classes: String? = null, content: FlowContent.() -> Unit) {
    div(listOfNotNull("pair", classes).joinToString(" ")) { content() }
}

internal fun FlowContent.closeButton(id: String, label: String) {
    button(type = ButtonType.button, classes = "icon-button") {
        this.id = id
        attributes["title"] = label
        attributes["aria-label"] = label
        icon("close")
    }
}

private fun FlowContent.labelled(id: String, label: String, control: FlowContent.() -> Unit) {
    div("labelled") {
        label("lbl") {
            htmlFor = id
            +label
        }
        control()
    }
}
