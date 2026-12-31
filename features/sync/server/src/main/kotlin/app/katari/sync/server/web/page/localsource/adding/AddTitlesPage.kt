package app.katari.sync.server.web.page.localsource.adding

import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.LibraryProfile
import app.katari.sync.server.localtitle.libraryPlaces
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.localsource.LocalSourceDevice
import app.katari.sync.server.web.page.localsource.LocalSourceView
import app.katari.sync.server.web.page.localsource.editor.chapterPanel
import app.katari.sync.server.web.page.localsource.editor.newTitleChapters
import app.katari.sync.server.web.page.localsource.editor.titleDetailsDialog
import app.katari.sync.server.web.page.localsource.isHidden
import app.katari.sync.server.web.page.localsource.libraryCard
import app.katari.sync.server.web.page.localsource.localSourceDevices
import app.katari.sync.server.web.page.localsource.respondLocalSourceView
import app.katari.sync.server.web.page.scriptData
import eu.kanade.tachiyomi.source.entry.EntryType
import io.ktor.server.application.ApplicationCall
import kotlinx.html.ButtonType
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.section
import kotlinx.html.ul
import kotlinx.serialization.Serializable

/** What the page titles are added on is made of. */
internal class AddTitlesContent(
    val devices: List<LocalSourceDevice>,
    val profiles: List<LibraryProfile>,
    /** Whether the person can also import from the server's folder. */
    val canImport: Boolean,
    /** What titles of each type can be looked up on; empty where the server doesn't do that. */
    val catalogs: Map<EntryType, String>,
)

internal fun SyncServices.addTitlesContent(accountId: Long, canImport: Boolean) = AddTitlesContent(
    devices = localSourceDevices(accountId),
    profiles = storage.libraryPlaces(accountId),
    canImport = canImport,
    catalogs = titleLookUp?.names.orEmpty(),
)

/**
 * The page the titles found in what was dropped are checked on before they are added. Its script
 * (`resources/web/adding/main.js`) lists them, since the browser has their files.
 */
internal suspend fun ApplicationCall.respondAddTitles(content: AddTitlesContent) =
    respondLocalSourceView(LocalSourceView.Add, "Add titles") {
        div("page-head sticky-head") {
            div("heading") {
                a(href = LOCAL_SOURCE_PATH, classes = "back") { +"← Local source" }
                h1 {
                    id = "heading"
                    role = "status"
                    +"Add titles"
                }
            }
            div("card-actions") {
                id = "adding-actions"
                isHidden = true
                button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                    id = "discard"
                    +"Discard"
                }
                button(type = ButtonType.button, classes = ButtonStyle.Filled.classes) {
                    id = "add"
                    +"Add"
                }
            }
        }
        p("error") {
            id = "problem"
            role = "alert"
            isHidden = true
        }
        dropPlace(content.canImport)
        if (content.devices.isNotEmpty()) libraryCard(content.devices, isHidden = true)
        section("card") {
            id = "found"
            isHidden = true
            div("card-head") {
                p("sub") { +"Change a name here. Open a title to check and change what is in it." }
                button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                    id = "combine"
                    +"Combine into one title"
                }
                addMenu("Files", ButtonStyle.Text)
            }
            ul("drafts") { id = "drafts" }
            div("unused") { id = "unused" }
        }
        newTitleChapters()
        chapterPanel(isNew = true)
        titleDetailsDialog(isNew = true, content.catalogs)
        scriptData("add-data", AddTitlesData(content.profiles))
    }

/** What the script of the page starts from. */
@Serializable
private class AddTitlesData(
    /** Where the titles can join on a device. */
    val profiles: List<LibraryProfile>,
)
