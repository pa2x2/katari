package app.katari.sync.server.web.page.localsource.importing

import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.LibraryProfile
import app.katari.sync.server.localtitle.importing.ImportFolder
import app.katari.sync.server.localtitle.importing.ImportableFolder
import app.katari.sync.server.localtitle.libraryPlaces
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.VERSIONED_ASSETS_PATH
import app.katari.sync.server.web.page.assetPath
import app.katari.sync.server.web.page.localsource.LocalSourceDevice
import app.katari.sync.server.web.page.localsource.editor.isHidden
import app.katari.sync.server.web.page.localsource.editor.libraryCard
import app.katari.sync.server.web.page.localsource.localSourceDevices
import app.katari.sync.server.web.page.postForm
import app.katari.sync.server.web.page.respondPage
import app.katari.sync.server.web.page.submitButton
import app.katari.sync.server.web.request.WebJson
import app.katari.sync.server.web.request.WebSecurityHeaders
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.UL
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.button
import kotlinx.html.details
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.link
import kotlinx.html.noScript
import kotlinx.html.p
import kotlinx.html.progress
import kotlinx.html.role
import kotlinx.html.script
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.summary
import kotlinx.html.ul
import kotlinx.html.unsafe
import kotlinx.serialization.Serializable
import java.io.IOException
import java.nio.file.Path

/** What the page titles are imported on is made of. */
internal class ImportContent(
    /** Where the titles are imported from. */
    val path: Path,
    /** Null when the server can't read what is there. */
    val folders: List<ListedFolder>?,
    val devices: List<LocalSourceDevice>,
    val profiles: List<LibraryProfile>,
    val nowMillis: Long,
)

/** A folder as the page lists it. */
internal class ListedFolder(val folder: ImportableFolder, val row: ImportRow)

internal fun SyncServices.importContent(accountId: Long, folder: ImportFolder) = ImportContent(
    path = folder.path,
    folders = listedFolders(accountId, folder),
    devices = localSourceDevices(accountId),
    profiles = storage.libraryPlaces(accountId),
    nowMillis = clock.now().toEpochMilliseconds(),
)

/** Those going on first, and those there is nothing to do with last. */
private fun SyncServices.listedFolders(accountId: Long, folder: ImportFolder): List<ListedFolder>? {
    // Before the titles, which then have all of those that ended
    val imports = importRows(accountId).associateBy { it.place }
    val titles = localTitles.list(accountId)
    val folders = try {
        folder.titles()
    } catch (_: IOException) {
        return null
    }
    return folders
        .map { listed ->
            val found = rowOf(listed, folderReading.read(accountId, listed, titles))
            val import = imports[listed.place]?.takeIf { it.isGoing || (it.isProblem && found.canImport) }
            ListedFolder(listed, import?.copy(bytes = found.bytes) ?: found)
        }
        .sortedByDescending {
            if (it.row.isGoing) {
                2
            } else if (it.row.canImport) {
                1
            } else {
                0
            }
        }
}

/** The page admins import titles on from a folder on the server's machine; its script is `importing/main.js`. */
internal suspend fun ApplicationCall.respondImport(content: ImportContent) {
    WebSecurityHeaders.allowScriptedUploads(this)
    val folders = content.folders.orEmpty()
    val (onServer, others) = folders.partition { it.row.link != null }
    val going = folders.map { it.row }.filter { it.isGoing }.map { it.place }
    val formToken = visitor.formToken
    val data = ImportData(formToken, going, content.profiles, IMPORT_TITLES_PATH, IMPORT_PROGRESS_PATH)
    respondPage(
        title = IMPORT_TITLES_LABEL,
        section = PageSection.LocalSource,
        head = {
            link(rel = "stylesheet", href = assetPath("editor/editor.css"))
            link(rel = "stylesheet", href = assetPath("importing/importing.css"))
            script(type = "module", src = "$VERSIONED_ASSETS_PATH/importing/main.js") {}
        },
    ) {
        noScript { p("error") { +"This page needs JavaScript. Turn it on in your browser, then reload the page." } }
        importHead(going.isNotEmpty(), formToken)
        p("error") {
            id = "problem"
            role = "alert"
            isHidden = true
        }
        if (others.any { it.row.canImport } && content.devices.isNotEmpty()) {
            libraryCard(content.devices, title = null, content.nowMillis)
        }
        section("card") {
            id = "folders"
            div("card-head") {
                h2 { +"Folders in ${content.path}" }
                span("sub") { id = "chosen-size" }
                button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                    id = "choose-all"
                    isHidden = true
                }
            }
            p("sub") {
                id = "status"
                role = "status"
            }
            when {
                content.folders == null -> p("sub empty") {
                    +"The server can't read this folder. Let the user it runs as read it."
                }
                folders.isEmpty() -> p("sub empty") {
                    +"Nothing is there yet. Make a folder for each title, put its files inside and reload this page."
                }
                others.isEmpty() -> p("sub empty") { +"Everything in it is on the server." }
                else -> ul("import-list") { others.forEach { folderRow(it) } }
            }
            if (onServer.isNotEmpty()) {
                details("on-server") {
                    summary { +"On the server already · ${onServer.size}" }
                    ul("import-list") { onServer.forEach { folderRow(it) } }
                }
            }
        }
        script(type = "application/json") {
            attributes["id"] = "import-data"
            // So no name in it can end the script
            unsafe { +WebJson.encodeToString(data).replace("<", "\\u003c") }
        }
    }
}

/** What the script of the page starts from. */
@Serializable
private class ImportData(
    val formToken: String,
    /** The places of the folders whose titles are being imported. */
    val going: List<String>,
    val profiles: List<LibraryProfile>,
    val importPath: String,
    val progressPath: String,
)

private fun FlowContent.importHead(isGoing: Boolean, formToken: String) {
    div("page-head editor-head") {
        div("editor-heading") {
            a(href = LOCAL_SOURCE_PATH, classes = "back") { +"← Local source" }
            h1 { +IMPORT_TITLES_LABEL }
        }
        div("card-actions") {
            div {
                id = "stop"
                isHidden = !isGoing
                postForm(STOP_IMPORT_PATH, formToken) { submitButton("Stop", ButtonStyle.Outlined) }
            }
            button(type = ButtonType.button, classes = ButtonStyle.Filled.classes) {
                id = "import"
                disabled = true
                +"Import"
            }
        }
    }
}

private fun UL.folderRow(listed: ListedFolder) {
    val row = listed.row
    li(if (row.isProblem) "problem" else null) {
        attributes["data-place"] = row.place
        label {
            input(InputType.checkBox) {
                attributes["autocomplete"] = "off"
                attributes["data-bytes"] = row.bytes.toString()
                disabled = !row.canImport
            }
            div("folder-text") {
                b { +listed.folder.name }
                p("sub") { +row.text }
                progress {
                    attributes["max"] = "1"
                    attributes["value"] = (row.copied ?: 0.0).toString()
                    attributes["aria-label"] = "Copying ${listed.folder.name}"
                    isHidden = row.copied == null
                }
            }
        }
        a(href = row.link, classes = ButtonStyle.Text.classes) {
            isHidden = row.link == null
            +"Open"
        }
    }
}
