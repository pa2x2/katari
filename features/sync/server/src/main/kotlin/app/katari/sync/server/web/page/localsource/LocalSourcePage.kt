package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.localtitle.ListedLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.VERSIONED_ASSETS_PATH
import app.katari.sync.server.web.page.assetPath
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_LABEL
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_PATH
import app.katari.sync.server.web.page.localsource.importing.ImportsSummary
import app.katari.sync.server.web.page.localsource.importing.importsCard
import app.katari.sync.server.web.page.notice
import app.katari.sync.server.web.page.respondPage
import app.katari.sync.server.web.page.usageBar
import app.katari.sync.server.web.page.usedOfLimitText
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.link
import kotlinx.html.p
import kotlinx.html.script

/** What the page of the account's local source shows. */
internal class LocalSourceContent(
    val account: AccountSummary,
    val titles: List<ListedLocalTitle>,
    val devices: List<LocalSourceDevice>,
    /** Null for someone who can't import any. */
    val imports: ImportsSummary?,
)

/** The titles of the account's local source, with which devices have each. */
internal suspend fun ApplicationCall.respondLocalSource(content: LocalSourceContent) {
    val token = visitor.formToken
    respondPage(
        title = "Local source",
        section = PageSection.LocalSource,
        head = {
            link(rel = "stylesheet", href = assetPath("localsource/localsource.css"))
            link(rel = "stylesheet", href = assetPath("titles/titles.css"))
            script(type = "module", src = "$VERSIONED_ASSETS_PATH/titles/main.js") {
                // So that the titles never show in another order first
                attributes["blocking"] = "render"
            }
        },
    ) {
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
        if (content.titles.isEmpty()) {
            div("card") {
                p("sub empty") {
                    +"No titles yet. Add one here, or turn on Local source in Katari under Settings → Sync, and the "
                    +"titles in that device's library come here."
                }
            }
        } else {
            titleGrid(content.titles, content.devices, token)
        }
    }
}
