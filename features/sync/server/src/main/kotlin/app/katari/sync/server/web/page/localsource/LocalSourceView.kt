package app.katari.sync.server.web.page.localsource

import app.katari.localtitle.file.AUDIO_EXTENSIONS
import app.katari.localtitle.file.PICTURE_EXTENSIONS
import app.katari.localtitle.file.SUBTITLE_EXTENSIONS
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.VERSIONED_ASSETS_PATH
import app.katari.sync.server.web.page.assetPath
import app.katari.sync.server.web.page.localsource.adding.ADD_TITLES_PATH
import app.katari.sync.server.web.page.localsource.adding.FIND_TITLES_PATH
import app.katari.sync.server.web.page.localsource.editor.ARRANGE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.LINKED_PICTURE_PATH
import app.katari.sync.server.web.page.localsource.editor.LOOK_UP_DESCRIPTION_PATH
import app.katari.sync.server.web.page.localsource.editor.LOOK_UP_PATH
import app.katari.sync.server.web.page.localsource.editor.SAVE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.TITLE_UPLOADS_PATH
import app.katari.sync.server.web.page.localsource.editor.USED_DETAILS_PATH
import app.katari.sync.server.web.page.localsource.several.ASK_TO_DELETE_SEVERAL_PATH
import app.katari.sync.server.web.page.localsource.several.CHANGE_SEVERAL_PATH
import app.katari.sync.server.web.page.localsource.several.DELETE_SEVERAL_PATH
import app.katari.sync.server.web.page.respondPage
import app.katari.sync.server.web.page.scriptData
import app.katari.sync.server.web.request.WebSecurityHeaders
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.INPUT
import kotlinx.html.InputType
import kotlinx.html.dialog
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.link
import kotlinx.html.noScript
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.serialization.Serializable

/** The pages of the local source, by what their script calls them. */
internal enum class LocalSourceView(val id: String) {
    Titles("titles"),
    Add("add"),
    Title("title"),
    Import("import"),
}

/**
 * A page of the local source. Its script (`resources/web/localsource/main.js`) opens another of them in its place,
 * without loading the page anew, so files are sent on while the person goes from one to the other. All of them
 * therefore load the same styles, and have what any of them may need.
 */
internal suspend fun ApplicationCall.respondLocalSourceView(
    view: LocalSourceView,
    title: String,
    content: FlowContent.() -> Unit,
) {
    WebSecurityHeaders.allowScriptedUploads(this)
    val data = LocalSourceData(visitor.formToken)
    respondPage(
        title = title,
        section = PageSection.LocalSource,
        head = {
            STYLES.forEach { link(rel = "stylesheet", href = assetPath(it)) }
            script(type = "module", src = "$VERSIONED_ASSETS_PATH/localsource/main.js") {
                // So that nothing shows first as it is before the script changes it
                attributes["blocking"] = "render"
            }
        },
    ) {
        attributes["data-view"] = view.id
        attributes["data-icons"] = ICONS_PATH
        noScript {
            p("error") {
                +"Adding and changing titles needs JavaScript. Turn it on in your browser, then reload the page."
            }
        }
        content()
        dialog("dialog") { id = "ask" }
        filePicker("pick-files", multiple = true)
        filePicker("pick-folder", multiple = true) { attributes["webkitdirectory"] = "" }
        filePicker("pick-picture", endings = PICTURE_EXTENSIONS)
        filePicker("pick-subtitles", endings = SUBTITLE_EXTENSIONS)
        filePicker("pick-audio", endings = AUDIO_EXTENSIONS)
        scriptData("local-source-data", data)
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

private val STYLES = listOf(
    "localsource/localsource.css",
    "titles/titles.css",
    "adding/adding.css",
    "editor/editor.css",
    "importing/importing.css",
)

/** What the script starts from on any of the pages. */
@Serializable
private class LocalSourceData(
    val formToken: String,
    val listPath: String,
    val addPath: String,
    val findPath: String,
    val arrangePath: String,
    val uploadsPath: String,
    val savePath: String,
    val picturesPath: String,
    val linkedPicturePath: String,
    val lookUpPath: String,
    val lookUpDescriptionPath: String,
    val usedDetailsPath: String,
    val titlesPath: String,
    val changeSeveralPath: String,
    val deleteSeveralPath: String,
    val askToDeleteSeveralPath: String,
    /** How much of a file is sent at once. */
    val partBytes: Long,
) {
    constructor(formToken: String) : this(
        formToken = formToken,
        listPath = LOCAL_SOURCE_PATH,
        addPath = ADD_TITLES_PATH,
        findPath = FIND_TITLES_PATH,
        arrangePath = ARRANGE_TITLE_PATH,
        uploadsPath = TITLE_UPLOADS_PATH,
        savePath = SAVE_TITLE_PATH,
        picturesPath = LOCAL_PICTURES_PATH,
        linkedPicturePath = LINKED_PICTURE_PATH,
        lookUpPath = LOOK_UP_PATH,
        lookUpDescriptionPath = LOOK_UP_DESCRIPTION_PATH,
        usedDetailsPath = USED_DETAILS_PATH,
        titlesPath = LOCAL_TITLES_PATH,
        changeSeveralPath = CHANGE_SEVERAL_PATH,
        deleteSeveralPath = DELETE_SEVERAL_PATH,
        askToDeleteSeveralPath = ASK_TO_DELETE_SEVERAL_PATH,
        partBytes = SyncHttp.MAX_PART_BYTES,
    )
}
