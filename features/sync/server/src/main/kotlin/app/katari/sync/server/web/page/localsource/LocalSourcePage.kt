package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_LABEL
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_PATH
import app.katari.sync.server.web.page.localsource.importing.ImportsSummary
import app.katari.sync.server.web.page.localsource.importing.importsCard
import app.katari.sync.server.web.page.notice
import app.katari.sync.server.web.page.respondPage
import app.katari.sync.server.web.page.rowMenu
import app.katari.sync.server.web.page.usageBar
import app.katari.sync.server.web.page.usedOfLimitText
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.UL
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.img
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.ul

/** What the page of the account's local source shows. */
internal class LocalSourceContent(
    val account: AccountSummary,
    val titles: List<StoredLocalTitle>,
    /** Those that take titles. */
    val devices: List<LocalSourceDevice>,
    /** Null for someone who can't import any. */
    val imports: ImportsSummary?,
)

/** The titles of the account's local source, with which devices have each. */
internal suspend fun ApplicationCall.respondLocalSource(content: LocalSourceContent) {
    val token = visitor.formToken
    respondPage("Local source", section = PageSection.LocalSource) {
        notice(this@respondLocalSource)
        div("page-head") {
            h1 { +"Local source" }
            div("card-actions") {
                content.imports?.let { linkButton(IMPORT_TITLES_LABEL, IMPORT_TITLES_PATH, ButtonStyle.Outlined) }
                linkButton("Add a title", ADD_LOCAL_TITLE_PATH, ButtonStyle.Filled)
            }
        }
        content.account.storageLimit?.let { limit ->
            div("card") {
                p("sub used") { +usedOfLimitText(content.account.storedBytes, limit) }
                usageBar(content.account.storedBytes, limit)
            }
        }
        content.imports?.let { importsCard(it) }
        div("card") {
            if (content.titles.isEmpty()) {
                p("sub empty") {
                    +"No titles yet. Add one here, or turn on Local source in Katari under Settings → Sync, and the "
                    +"titles in that device's library come here."
                }
            } else {
                ul("titles") { content.titles.forEach { titleRow(it, content.devices, token) } }
            }
        }
    }
}

private fun UL.titleRow(title: StoredLocalTitle, devices: List<LocalSourceDevice>, formToken: String) {
    li {
        span("cover") {
            attributes["aria-hidden"] = "true"
            when (val cover = title.cover) {
                null -> +title.name.take(1).uppercase()
                else -> img(src = localPicturePath(cover.sha256), alt = "") { attributes["loading"] = "lazy" }
            }
        }
        div("title-text") {
            b { a(href = localTitlePath(title.key)) { +title.name } }
            p("sub") { +titleSummary(title) }
        }
        p("sub title-devices") {
            +devices.filter { it.hasInLibrary(title) }.joinToString { it.linked.description.name }
                .ifEmpty { "Not added yet" }
        }
        titleMenu(title, devices, formToken)
    }
}

/** What can be done with [title], under the button at the end of its row. */
private fun FlowContent.titleMenu(title: StoredLocalTitle, devices: List<LocalSourceDevice>, formToken: String) {
    rowMenu("More for ${title.name}") {
        linkButton("Edit", localTitlePath(title.key), ButtonStyle.Text)
        deleteTitleOpener(title)
    }
    deleteTitleDialog(title, devices, formToken, pagePath = LOCAL_SOURCE_PATH)
}
