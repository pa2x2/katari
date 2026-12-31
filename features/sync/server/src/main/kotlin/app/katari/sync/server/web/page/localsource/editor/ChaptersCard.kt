package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.localsource.adding.addMenu
import app.katari.sync.server.web.page.localsource.closeButton
import app.katari.sync.server.web.page.localsource.isHidden
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.ol
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.tabIndex

/** The title's chapters, and the files that none of them uses. */
internal fun FlowContent.chaptersCard() {
    section("card") {
        id = "chapters"
        div("card-head list-head") {
            h2 {
                id = "chapters-heading"
                tabIndex = "-1"
            }
            button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                id = "sort-by-name"
                isHidden = true
                +"Sort by name"
            }
            addMenu("Add files", ButtonStyle.Text)
        }
        selectionBar()
        div("out-of-order") {
            id = "out-of-order"
            role = "status"
            isHidden = true
            span { +"The numbers don't follow this order." }
            button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                id = "number-in-order"
                +"Number in this order"
            }
        }
        p("sub empty") {
            id = "no-chapters"
            isHidden = true
        }
        ol("chapter-list") { id = "chapter-list" }
        div("unused") { id = "unused" }
        // Where a chapter went, for those who can't see it move
        p("hidden-label") {
            id = "moved"
            role = "status"
        }
    }
}

private fun FlowContent.selectionBar() {
    div("selection") {
        id = "selection"
        isHidden = true
        closeButton("clear-selection", "Select none")
        span {
            id = "selection-count"
            role = "status"
        }
        button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
            id = "select-all"
            +"All"
        }
        button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
            id = "renumber"
            +"Renumber…"
        }
        button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
            id = "move-to-part"
            +"Move to part…"
        }
        button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
            id = "download-chapters"
            +"Download"
        }
        button(type = ButtonType.button, classes = ButtonStyle.DangerText.classes) {
            id = "delete-chapters"
            +"Delete"
        }
    }
}
