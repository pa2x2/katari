package app.katari.sync.server.web.page.localsource.importing

import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.importing.ImportState
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.plural
import app.katari.sync.server.web.page.setting
import kotlinx.html.FlowContent
import kotlinx.html.div

/** How many titles are being imported into an account, and how many weren't without the person knowing yet. */
internal class ImportsSummary(val going: Int, val failed: Int)

internal fun SyncServices.importsSummary(accountId: Long): ImportsSummary {
    val imports = titleImports.of(accountId)
    return ImportsSummary(
        going = imports.count { it.isGoing },
        failed = imports.count { it.state is ImportState.Failed && !it.isSeen },
    )
}

/** Leads back to the page of the imports, where there is something about them to see. */
internal fun FlowContent.importsCard(imports: ImportsSummary) {
    if (imports.going == 0 && imports.failed == 0) return
    val failed = "${plural(imports.failed.toLong(), "title")} couldn't be imported"
    div("card") {
        if (imports.going > 0) {
            setting(
                title = "Importing ${plural(imports.going.toLong(), "title")}",
                description = if (imports.failed > 0) "$failed." else "The server is copying their files.",
            ) { linkButton("Show", IMPORT_TITLES_PATH, ButtonStyle.Outlined) }
        } else {
            setting(failed, "See what was wrong and try again.") {
                linkButton("Show", IMPORT_TITLES_PATH, ButtonStyle.Outlined)
            }
        }
    }
}
