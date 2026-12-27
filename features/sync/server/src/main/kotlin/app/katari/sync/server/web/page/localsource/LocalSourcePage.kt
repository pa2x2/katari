package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.localtitle.LibraryProfile
import app.katari.sync.server.localtitle.ListedLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.localsource.adding.addMenu
import app.katari.sync.server.web.page.localsource.adding.dropPlace
import app.katari.sync.server.web.page.localsource.importing.ImportsSummary
import app.katari.sync.server.web.page.localsource.importing.importsCard
import app.katari.sync.server.web.page.localsource.several.severalTitlesBar
import app.katari.sync.server.web.page.localsource.several.severalTitlesDialogs
import app.katari.sync.server.web.page.notice
import app.katari.sync.server.web.page.scriptData
import app.katari.sync.server.web.page.usageBar
import app.katari.sync.server.web.page.usedOfLimitText
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.serialization.Serializable

/** What the page of the account's local source shows. */
internal class LocalSourceContent(
    val account: AccountSummary,
    val titles: List<ListedLocalTitle>,
    val devices: List<LocalSourceDevice>,
    /** Where titles can join a library on a device. */
    val profiles: List<LibraryProfile>,
    /** Null for someone who can't import any. */
    val imports: ImportsSummary?,
)

/** What the script of the page starts from. */
@Serializable
private class LocalSourcePageData(val profiles: List<LibraryProfile>)

/** The titles of the account's local source, with which devices have each. */
internal suspend fun ApplicationCall.respondLocalSource(content: LocalSourceContent) {
    val token = visitor.formToken
    val canImport = content.imports != null
    respondLocalSourceView(LocalSourceView.Titles, "Local source") {
        notice(this@respondLocalSource)
        div("page-head") {
            id = "list-head"
            h1 { +"Local source" }
            if (content.titles.isNotEmpty()) addMenu("Add titles", ButtonStyle.Filled, canImport)
        }
        content.account.storageLimit?.let { limit ->
            div("card") {
                p("sub used") { +usedOfLimitText(content.account.storedBytes, limit) }
                usageBar(content.account.storedBytes, limit)
            }
        }
        content.imports?.let { importsCard(it) }
        div {
            id = "title-list"
            if (content.titles.isEmpty()) {
                dropPlace(canImport)
                p("sub after-drop-place") {
                    +"Titles from a device come here once Local source is on in Katari there, under Settings → Sync."
                }
            }
            titleGrid(content.titles, content.devices, token)
        }
        severalTitlesBar(content.devices)
        severalTitlesDialogs(content.devices)
        scriptData("titles-data", LocalSourcePageData(content.profiles))
    }
}
