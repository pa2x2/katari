package app.katari.sync.server.web.page

import app.katari.sync.server.ServerVersion
import app.katari.sync.server.web.request.WebVisitor
import app.katari.sync.server.web.request.WebVisitorKey
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.html.respondHtml
import kotlinx.html.FlowContent
import kotlinx.html.HTML
import kotlinx.html.MAIN
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.div
import kotlinx.html.footer
import kotlinx.html.head
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.script
import kotlinx.html.title

/** Where the stylesheet, script, font and logo are served from; the server's resources under `web/`. */
internal const val ASSETS_PATH = "/assets"

/**
 * The address pages load [file] from, under the server's version so a browser that cached an older server's asset
 * fetches this one's with the pages that need it.
 */
internal fun assetPath(file: String): String = "$ASSETS_PATH/$file?v=${ServerVersion.name}"

/** The website's guide to running the server: setup, accounts, HTTPS and updating. */
private const val GUIDE_URL = "https://pa2x2.github.io/katari/docs/sync-server/"
internal const val SERVER_UPDATE_GUIDE_URL = "${GUIDE_URL}#update"
internal const val WEBSITE_URL = "https://pa2x2.github.io/katari/"

internal suspend fun ApplicationCall.respondPage(
    title: String,
    status: HttpStatusCode = HttpStatusCode.OK,
    section: PageSection? = null,
    content: MAIN.() -> Unit,
) {
    // Absent only when finding the visitor itself failed; the failure page then shows as to someone signed out.
    val visitor = attributes.getOrNull(WebVisitorKey)
    respondHtml(status) { katariPage(title, visitor, section, content) }
}

private fun HTML.katariPage(title: String, visitor: WebVisitor?, section: PageSection?, content: MAIN.() -> Unit) {
    lang = "en"
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        meta(name = "color-scheme", content = "light dark")
        title("$title · Katari sync")
        link(rel = "stylesheet", href = assetPath("katari.css"))
        link(rel = "icon", href = assetPath("logo.svg"), type = "image/svg+xml")
        script(src = assetPath("katari.js")) { defer = true }
    }
    body {
        pageHeader(visitor, section)
        main("body") { content() }
        footer("foot") {
            // Admins, who upgrade the server, see its version; nobody else is told which version runs.
            if (visitor?.account?.isAdmin == true) +"Katari sync server ${ServerVersion.name} · "
            visitor?.newerServer?.let { newer ->
                a(href = newer.page, target = "_blank") {
                    attributes["rel"] = "noopener"
                    +"${newer.version} is available"
                }
                +" · "
            }
            a(href = GUIDE_URL, target = "_blank") {
                attributes["rel"] = "noopener"
                +"Help"
            }
        }
    }
}

/** A card centred on the page, for one form or message; [wide] for one that sets content side by side. */
internal fun FlowContent.centreCard(wide: Boolean = false, content: FlowContent.() -> Unit) {
    div(if (wide) "card center wide" else "card center") { content() }
}
