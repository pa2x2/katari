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
        chapterList(isNew = false) { addMenu("Add files", ButtonStyle.Text) }
        div("unused") { id = "unused" }
    }
}

/** The chapters of a title that isn't added yet, which the page's script shows under the title that is open. */
internal fun FlowContent.newTitleChapters() {
    div {
        id = "chapters"
        isHidden = true
        chapterList(isNew = true) {
            button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                id = "select-chapters"
                +"Select chapters"
            }
        }
    }
}

private fun FlowContent.chapterList(isNew: Boolean, lastAction: FlowContent.() -> Unit) {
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
        lastAction()
    }
    selectionBar(isNew)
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
    // Where a chapter went, for those who can't see it move
    p("hidden-label") {
        id = "moved"
        role = "status"
    }
}

private fun FlowContent.selectionBar(isNew: Boolean) {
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
            isHidden = isNew
            +"Download"
        }
        button(type = ButtonType.button, classes = ButtonStyle.DangerText.classes) {
            id = "delete-chapters"
            +(if (isNew) "Leave out" else "Delete")
        }
    }
}
