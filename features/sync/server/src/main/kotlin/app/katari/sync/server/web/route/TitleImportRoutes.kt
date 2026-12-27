package app.katari.sync.server.web.route

import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.localsource.importing.IMPORT_PROGRESS_PATH
import app.katari.sync.server.web.page.localsource.importing.IMPORT_TITLES_PATH
import app.katari.sync.server.web.page.localsource.importing.ImportRequest
import app.katari.sync.server.web.page.localsource.importing.STOP_IMPORT_PATH
import app.katari.sync.server.web.page.localsource.importing.importContent
import app.katari.sync.server.web.page.localsource.importing.importRows
import app.katari.sync.server.web.page.localsource.importing.respondImport
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.receiveJson
import app.katari.sync.server.web.request.respondJson
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/**
 * Importing titles into the admin's own account from a folder on the server's machine. Only for admins, as the folder
 * can hold what the people they invited aren't to see.
 */
internal fun Route.titleImportRoutes(services: SyncServices) {
    group("title import") {
        install(RequireAdmin)

        get(IMPORT_TITLES_PATH) {
            val folder = services.titleImports.folder?.takeIf { it.isThere } ?: return@get call.respondNotFound()
            call.respondImport(storage { services.importContent(call.signedIn.id, folder) })
        }
        post(IMPORT_TITLES_PATH) {
            val request = call.receiveJson<ImportRequest>(services.config.maxRequestBytes)
            services.titleImports.request(call.signedIn.id, request.places, request.library)
            call.respondJson(services.importRows(call.signedIn.id))
        }
        get(IMPORT_PROGRESS_PATH) { call.respondJson(services.importRows(call.signedIn.id)) }
        post(STOP_IMPORT_PATH) {
            services.titleImports.stop(call.signedIn.id)
            call.respondSeeOther(IMPORT_TITLES_PATH)
        }
    }
}
