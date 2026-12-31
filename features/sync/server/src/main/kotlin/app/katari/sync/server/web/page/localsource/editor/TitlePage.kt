package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.localsource.LocalSourceView
import app.katari.sync.server.web.page.localsource.deleteTitleDialog
import app.katari.sync.server.web.page.localsource.deleteTitleOpener
import app.katari.sync.server.web.page.localsource.deviceChips
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.localTitlePath
import app.katari.sync.server.web.page.localsource.respondLocalSourceView
import app.katari.sync.server.web.page.rowMenu
import app.katari.sync.server.web.page.scriptData
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.span

/**
 * The page of a title of the local source: what it is, the devices that have it, and its chapters. Everything that
 * stays in place is written here. Its script (`resources/web/editor/main.js`) fills it in, and keeps each change as it
 * is made.
 */
internal suspend fun ApplicationCall.respondTitlePage(content: TitlePageContent) {
    val formToken = visitor.formToken
    val name = content.title.name
    respondLocalSourceView(LocalSourceView.Title, name) {
        div("wash") {
            id = "wash"
            isHidden = true
        }
        a(href = LOCAL_SOURCE_PATH, classes = "back") { +"← Local source" }
        div("hero") {
            button(type = ButtonType.button, classes = "cover") {
                id = "title-cover"
                attributes["title"] = "Change cover"
                attributes["aria-label"] = "Change cover"
            }
            div("hero-text") {
                h1 {
                    id = "heading"
                    +name
                }
                p { id = "byline" }
                p("sub") { id = "about" }
                p("description") { id = "shown-description" }
                button(type = ButtonType.button, classes = "bt t more-text") {
                    id = "more-description"
                    isHidden = true
                }
                div("hero-actions") {
                    button(type = ButtonType.button, classes = "${ButtonStyle.Outlined.classes} with-icon") {
                        id = "edit-details"
                        icon("edit")
                        +"Edit details"
                    }
                    rowMenu("More for $name") { titleMenu(content) }
                }
            }
        }
        if (content.devices.isNotEmpty()) {
            div("library") {
                id = "library"
                span("sub") { +"In library on" }
                deviceChips(content.devices, content.title)
            }
        }
        p("error") {
            id = "problem"
            role = "alert"
            isHidden = true
        }
        chaptersCard()
        chapterPanel(isNew = false)
        titleDetailsDialog(isNew = false, content.catalogs)
        deleteTitleDialog(content.title, content.devices, formToken, pagePath = localTitlePath(content.title.key))
        scriptData("title-data", TitlePageData(content.edited, content.profiles))
    }
}

private fun FlowContent.titleMenu(content: TitlePageContent) {
    menuButton("select-chapters", "Select chapters")
    menuButton("download-all", "Download all")
    menuButton("change-cover", "Change cover")
    menuButton("change-background", "Change background")
    deleteTitleOpener(content.title)
}

private fun FlowContent.menuButton(id: String, label: String) {
    button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
        this.id = id
        +label
    }
}
