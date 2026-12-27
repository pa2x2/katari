package app.katari.sync.server.web.page.localsource.editor

import app.katari.core.common.entry.EntryStatus
import app.katari.localtitle.details.inDetails
import app.katari.localtitle.file.AUDIO_EXTENSIONS
import app.katari.localtitle.file.PICTURE_EXTENSIONS
import app.katari.localtitle.file.SUBTITLE_EXTENSIONS
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.VERSIONED_ASSETS_PATH
import app.katari.sync.server.web.page.assetPath
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.localsource.ORDERED_TYPES
import app.katari.sync.server.web.page.localsource.chipsField
import app.katari.sync.server.web.page.localsource.closeButton
import app.katari.sync.server.web.page.localsource.fieldPair
import app.katari.sync.server.web.page.localsource.icon
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.libraryCard
import app.katari.sync.server.web.page.localsource.longTextField
import app.katari.sync.server.web.page.localsource.selectField
import app.katari.sync.server.web.page.localsource.switchField
import app.katari.sync.server.web.page.localsource.textField
import app.katari.sync.server.web.page.localsource.typeIcon
import app.katari.sync.server.web.page.localsource.typeName
import app.katari.sync.server.web.page.respondPage
import app.katari.sync.server.web.page.scriptData
import app.katari.sync.server.web.request.WebSecurityHeaders
import app.katari.sync.server.web.request.visitor
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import io.ktor.server.application.ApplicationCall
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.INPUT
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.dialog
import kotlinx.html.div
import kotlinx.html.fieldSet
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.h3
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.legend
import kotlinx.html.link
import kotlinx.html.noScript
import kotlinx.html.ol
import kotlinx.html.option
import kotlinx.html.p
import kotlinx.html.progress
import kotlinx.html.role
import kotlinx.html.script
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.tabIndex
import kotlinx.html.ul

/**
 * The page a title of the local source is added on, or changed on when the account has it already. Everything that
 * stays in place is written here; its script (`resources/web/editor/main.js`) fills it in, since files are put in order
 * while others are still being sent.
 */
internal suspend fun ApplicationCall.respondTitleEditor(content: EditorContent) {
    WebSecurityHeaders.allowScriptedUploads(this)
    val edited = content.edited
    val data = EditorData(visitor.formToken, edited, content.profiles)
    val heading = edited?.name ?: "Add a title"
    respondPage(
        title = heading,
        section = PageSection.LocalSource,
        head = {
            link(rel = "stylesheet", href = assetPath("localsource/localsource.css"))
            link(rel = "stylesheet", href = assetPath("editor/editor.css"))
            script(type = "module", src = "$VERSIONED_ASSETS_PATH/editor/main.js") {}
        },
    ) {
        noScript { p("error") { +"This page needs JavaScript. Turn it on in your browser, then reload the page." } }
        div("editor") {
            id = "editor"
            editorHead(heading, saves = if (edited == null) "Add title" else "Save")
            p("error") {
                id = "problem"
                role = "alert"
                isHidden = true
            }
            div("editor-columns") {
                id = "editor-columns"
                // Until the script can take in what is written
                attributes["inert"] = ""
                detailsCard()
                div("editor-main") {
                    filesCard(edited?.type)
                    if (content.devices.isNotEmpty()) libraryCard(content.devices, content.title, content.nowMillis)
                    chaptersCard()
                    unplacedCard()
                }
                chapterPanel()
            }
        }
        dialog("dialog") { id = "ask" }
        filePicker("pick-files", multiple = true)
        filePicker("pick-folder", multiple = true) { attributes["webkitdirectory"] = "" }
        filePicker("pick-picture", endings = PICTURE_EXTENSIONS)
        filePicker("pick-subtitles", endings = SUBTITLE_EXTENSIONS)
        filePicker("pick-audio", endings = AUDIO_EXTENSIONS)
        scriptData("editor-data", data)
    }
}

/** On a phone, an open chapter is a page of its own, and the head names that one instead. */
private fun FlowContent.editorHead(heading: String, saves: String) {
    div("page-head sticky-head") {
        div("heading of-title") {
            a(href = LOCAL_SOURCE_PATH, classes = "back") { +"← Local source" }
            h1 {
                id = "heading"
                +heading
            }
        }
        div("heading of-chapter") {
            button(type = ButtonType.button, classes = "back") { id = "close-chapter-page" }
            h1 {
                id = "chapter-heading"
                tabIndex = "-1"
            }
        }
        div("card-actions") {
            linkButton("Discard", LOCAL_SOURCE_PATH, ButtonStyle.Text)
            button(type = ButtonType.button, classes = ButtonStyle.Filled.classes) {
                id = "save"
                +saves
            }
        }
    }
}

private fun FlowContent.detailsCard() {
    section("card") {
        id = "details"
        attributes["aria-label"] = "Details"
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
        chipsField("alternativeTitles", "Other titles")
        fieldPair {
            textField("author", "Author")
            textField("artist", "Artist")
        }
        fieldPair {
            selectField("status", "Status") {
                EntryStatus.entries.forEach { status ->
                    option {
                        value = status.inDetails
                        +status.inDetails.replaceFirstChar(Char::titlecase)
                    }
                }
            }
            selectField("language", "Language") { languageOptions() }
        }
        chipsField("genre", "Genres")
        longTextField("description", "Description")
        div {
            id = "reading-mode-field"
            selectField("readingMode", "Reading mode") {
                option {
                    value = ""
                    +"As set in Katari"
                }
                EntryReadingMode.entries.forEach { mode ->
                    option {
                        value = mode.inDetails
                        +mode.inDetails.replaceFirstChar(Char::titlecase)
                    }
                }
            }
        }
        switchField("singleChapter", "Single title")
    }
}

private fun FlowContent.picture(id: String, label: String) {
    div("picture $id") {
        this.id = id
        button(type = ButtonType.button, classes = "bt") { +label }
    }
}

private fun FlowContent.filesCard(type: EntryType?) {
    section("card") {
        id = "files"
        div("card-head") {
            h2 { +"Files" }
            if (type == null) typeChoice() else span("sub") { +typeName(type) }
        }
        div("drop") {
            id = "drop"
            icon("upload")
            div("drop-text") {
                p("drop-heading") { +"Drop files or a folder here" }
                p("sub") { id = "drop-hint" }
            }
            div("card-actions") {
                pickButton("Choose files", "pick-files")
                pickButton("Choose folder", "pick-folder")
            }
        }
        div {
            id = "sending"
            isHidden = true
            progress {
                attributes["max"] = "1"
                attributes["aria-label"] = "Sending files"
            }
            p("sub") {
                span { role = "status" }
                button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                    id = "send-again"
                    +"Try again"
                }
            }
        }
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
                +typeName(type)
            }
        }
    }
}

private fun FlowContent.pickButton(label: String, picker: String) {
    button(type = ButtonType.button, classes = ButtonStyle.Outlined.classes) {
        attributes["data-picks"] = picker
        +label
    }
}

private fun FlowContent.chaptersCard() {
    section("card") {
        id = "chapters"
        isHidden = true
        div("card-head list-head") {
            h2 {
                id = "chapters-heading"
                tabIndex = "-1"
            }
            button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                id = "sort-by-name"
                +"Sort by name"
            }
            button(type = ButtonType.button, classes = "${ButtonStyle.Text.classes} with-icon beside-panel") {
                attributes["data-picks"] = "pick-files"
                icon("add")
                +"Add files"
            }
        }
        div("selection") {
            id = "selection"
            isHidden = true
            closeButton("clear-selection", "Choose none")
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
            button(type = ButtonType.button, classes = ButtonStyle.DangerText.classes) {
                id = "delete-chapters"
                +"Delete"
            }
        }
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
}

private fun FlowContent.unplacedCard() {
    section("card") {
        id = "unplaced"
        isHidden = true
        div("card-head") {
            h2 { +"Not placed yet" }
            span("tag alert") { id = "unplaced-count" }
        }
        ul("unplaced-list") { id = "unplaced-list" }
    }
}

/** The fields of the chapter that is open, beside the list, or alone on a phone. */
private fun FlowContent.chapterPanel() {
    section("card") {
        id = "panel"
        isHidden = true
        div("card-head") {
            h2 {
                id = "panel-heading"
                tabIndex = "-1"
            }
            closeButton("close-panel", "Close")
        }
        p("sub file-name") { id = "chapter-file" }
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
}

/** Opened by the page's buttons, since a browser's own file field can't be drawn as they are. */
private fun FlowContent.filePicker(
    id: String,
    multiple: Boolean = false,
    endings: Set<String> = emptySet(),
    more: INPUT.() -> Unit = {},
) {
    input(InputType.file, classes = "hidden-label") {
        this.id = id
        this.multiple = multiple
        if (endings.isNotEmpty()) attributes["accept"] = endings.joinToString(",") { ".$it" }
        attributes["tabindex"] = "-1"
        attributes["aria-hidden"] = "true"
        more()
    }
}
