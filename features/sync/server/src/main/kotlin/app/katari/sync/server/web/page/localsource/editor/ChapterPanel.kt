package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.localsource.closeButton
import app.katari.sync.server.web.page.localsource.fieldPair
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.longTextField
import app.katari.sync.server.web.page.localsource.selectField
import app.katari.sync.server.web.page.localsource.switchField
import app.katari.sync.server.web.page.localsource.textField
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.h3
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.section
import kotlinx.html.tabIndex
import kotlinx.html.ul

/** The fields of the chapter that is open, over the side of the page, or over all of it on a phone. */
internal fun FlowContent.chapterPanel(isNew: Boolean) {
    section("panel") {
        id = "panel"
        isHidden = true
        attributes["aria-labelledby"] = "panel-heading"
        div("card-head") {
            h2 {
                id = "panel-heading"
                tabIndex = "-1"
            }
            closeButton("close-panel", "Close")
        }
        p("sub file-name") { id = "chapter-file" }
        button(type = ButtonType.button, classes = "${ButtonStyle.Text.classes} with-icon") {
            id = "download-chapter"
            isHidden = isNew
            icon("download")
            +"Download"
        }
        fieldPair("wide-first") {
            textField("chapter-name", "Name")
            textField("chapter-number", "Number", problemId = "number-problem")
        }
        p("field-error") {
            id = "number-problem"
            role = "alert"
            isHidden = true
        }
        fieldPair {
            selectField("chapter-part", "Part") {}
            div("labelled") {
                label("lbl") {
                    htmlFor = "chapter-date"
                    +"Date"
                }
                input(InputType.date, classes = "in") { id = "chapter-date" }
            }
        }
        longTextField("chapter-summary", "Summary")
        switchField("chapter-filler", "Filler")
        stillField()
        tracksField()
        div("panel-actions") {
            button(type = ButtonType.button, classes = ButtonStyle.DangerText.classes) { id = "delete-chapter" }
        }
    }
}

private fun FlowContent.stillField() {
    h3("lbl") { +"Still" }
    div("still") {
        id = "still"
        div("still-picture")
        button(type = ButtonType.button, classes = ButtonStyle.Outlined.classes) { id = "choose-still" }
        button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
            id = "remove-still"
            +"Remove"
        }
    }
}

private fun FlowContent.tracksField() {
    div {
        id = "tracks"
        h3("lbl") { +"Subtitles" }
        ul("tracks") { id = "subtitles" }
        h3("lbl") { +"Audio" }
        ul("tracks") { id = "audio" }
        button(type = ButtonType.button, classes = "${ButtonStyle.Text.classes} with-icon") {
            id = "add-track"
            icon("add")
            +"Add a track…"
        }
    }
}
