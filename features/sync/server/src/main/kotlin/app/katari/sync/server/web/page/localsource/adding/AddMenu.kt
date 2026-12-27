package app.katari.sync.server.web.page.localsource.adding

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_LABEL
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_PATH
import app.katari.sync.server.web.page.localsource.pickButton
import kotlinx.html.FlowContent
import kotlinx.html.details
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.summary

/** The ways to bring files in, under a button called [label]; with [canImport] also from the server's folder. */
internal fun FlowContent.addMenu(label: String, style: ButtonStyle, canImport: Boolean = false) {
    details("menu-of add-menu") {
        summary("${style.classes} with-icon") {
            icon("add")
            +label
        }
        div("menu") {
            pickButton("Choose files", "pick-files", ButtonStyle.Text)
            pickButton("Choose folder", "pick-folder", ButtonStyle.Text)
            if (canImport) linkButton(IMPORT_TITLES_LABEL, IMPORT_TITLES_PATH, ButtonStyle.Text)
        }
    }
}

/** Where files are dropped while there is nothing else to show. */
internal fun FlowContent.dropPlace(canImport: Boolean) {
    div("card drop-place") {
        id = "drop-place"
        span("drop-icon") { icon("upload") }
        p("drop-heading") { +"Drop files or folders here" }
        p("sub") { +"A folder becomes one title with everything in it. Loose files become a title each." }
        div("card-actions") {
            pickButton("Choose files", "pick-files", ButtonStyle.Filled)
            pickButton("Choose folder", "pick-folder", ButtonStyle.Outlined)
            if (canImport) linkButton(IMPORT_TITLES_LABEL, IMPORT_TITLES_PATH, ButtonStyle.Outlined)
        }
    }
}
