package app.katari.sync.server.web.page.localsource.importing

import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.LibraryProfile
import app.katari.sync.server.localtitle.importing.ImportFolder
import app.katari.sync.server.localtitle.importing.ImportableFolder
import app.katari.sync.server.localtitle.libraryPlaces
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.localsource.LocalSourceDevice
import app.katari.sync.server.web.page.localsource.LocalSourceView
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.libraryCard
import app.katari.sync.server.web.page.localsource.localSourceDevices
import app.katari.sync.server.web.page.localsource.respondLocalSourceView
import app.katari.sync.server.web.page.postForm
import app.katari.sync.server.web.page.scriptData
import app.katari.sync.server.web.page.submitButton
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
import kotlinx.html.p
import kotlinx.html.progress
import kotlinx.html.role
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.summary
import kotlinx.html.ul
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
)

/** A folder as the page lists it. */
internal class ListedFolder(val folder: ImportableFolder, val row: ImportRow)

internal fun SyncServices.importContent(accountId: Long, folder: ImportFolder) = ImportContent(
    path = folder.path,
    folders = listedFolders(accountId, folder),
    devices = localSourceDevices(accountId),
    profiles = storage.libraryPlaces(accountId),
)

/** Those going on first, and those there is nothing to do with last. */
private fun SyncServices.listedFolders(accountId: Long, folder: ImportFolder): List<ListedFolder>? {
    // Before the titles, which then have all of those that ended
    val imports = importRows(accountId).associateBy { it.place }
    val titles = localTitles.folders(accountId)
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
    val folders = content.folders.orEmpty()
    val (onServer, others) = folders.partition { it.row.link != null }
    val going = folders.map { it.row }.filter { it.isGoing }.map { it.place }
    val formToken = visitor.formToken
    val data = ImportData(going, content.profiles, IMPORT_TITLES_PATH, IMPORT_PROGRESS_PATH)
    respondLocalSourceView(LocalSourceView.Import, IMPORT_TITLES_LABEL) {
        importHead(going.isNotEmpty(), formToken)
        p("error") {
            id = "problem"
            role = "alert"
            isHidden = true
        }
        if (others.any { it.row.canImport } && content.devices.isNotEmpty()) {
            libraryCard(content.devices)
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
                id = "import-status"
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
        scriptData("import-data", data)
    }
}

/** What the script of the page starts from. */
@Serializable
private class ImportData(
    /** The places of the folders whose titles are being imported. */
    val going: List<String>,
    val profiles: List<LibraryProfile>,
    val importPath: String,
    val progressPath: String,
)

private fun FlowContent.importHead(isGoing: Boolean, formToken: String) {
    div("page-head sticky-head") {
        div("heading") {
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
