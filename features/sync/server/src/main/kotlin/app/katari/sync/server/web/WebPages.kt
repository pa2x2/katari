package app.katari.sync.server.web

import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.group
import app.katari.sync.server.web.page.ASSETS_PATH
import app.katari.sync.server.web.page.VERSIONED_ASSETS_PATH
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.webRequests
import app.katari.sync.server.web.route.adminRoutes
import app.katari.sync.server.web.route.joinRoute
import app.katari.sync.server.web.route.localSourceRoutes
import app.katari.sync.server.web.route.ownAccountRoutes
import app.katari.sync.server.web.route.ownBackupRoutes
import app.katari.sync.server.web.route.setupRoutes
import app.katari.sync.server.web.route.signInRoutes
import app.katari.sync.server.web.route.startRoute
import app.katari.sync.server.web.route.titleDownloadRoutes
import app.katari.sync.server.web.route.titleEditorRoutes
import app.katari.sync.server.web.route.titleImportRoutes
import io.ktor.http.CacheControl
import io.ktor.server.application.Application
import io.ktor.server.http.content.staticResources
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

/**
 * The server's own web page, beside the sync API: setting the server up, signing in, admins managing accounts, and
 * everyone managing their own devices and data. Plain HTML forms that work without JavaScript, rendered here; the
 * script they share only adds copy buttons. The pages local titles are edited and imported on are the exception, since
 * files are put in order while others are still being sent or copied.
 */
fun Application.webPages(services: SyncServices) {
    routing {
        listOf(ASSETS_PATH, VERSIONED_ASSETS_PATH).forEach { path ->
            staticResources(path, "web") {
                cacheControl { listOf(CacheControl.MaxAge(maxAgeSeconds = ASSET_MAX_AGE_SECONDS)) }
            }
        }
        group("web pages") {
            install(webRequests(services))
            setupRoutes(services)
            signInRoutes(services)
            startRoute(services)
            joinRoute(services)
            adminRoutes(services)
            localSourceRoutes(services)
            titleEditorRoutes(services)
            titleDownloadRoutes(services)
            titleImportRoutes(services)
            ownAccountRoutes(services)
            ownBackupRoutes(services)
            // Any other address a browser opens, below every route above in precedence.
            get("{...}") { call.respondNotFound() }
        }
    }
}

// An hour: pages ask for each asset under the server's version (assetPath), so an upgrade never meets a cached one.
private const val ASSET_MAX_AGE_SECONDS = 60 * 60
