package app.katari.sync.server.web.route

import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.localsource.editor.TITLE_ZIPS_PATH
import app.katari.sync.server.web.page.localsource.editor.ZipAnswer
import app.katari.sync.server.web.page.localsource.editor.ZipRequest
import app.katari.sync.server.web.page.localsource.localTitlePath
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.receiveJson
import app.katari.sync.server.web.request.respondJson
import io.ktor.http.ContentType
import io.ktor.server.http.content.LocalPathContent
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Where the page of a title has the browser save the title's files from. */
internal fun Route.titleDownloadRoutes(services: SyncServices) {
    group("title downloads") {
        install(RequireSignIn)

        get("${localTitlePath("{key}")}/file") {
            val key = checkNotNull(call.parameters["key"])
            val path = call.request.queryParameters["path"].orEmpty()
            val file = storage { services.titleDownloads.file(call.signedIn.id, key, path) }
                ?: return@get call.respondNotFound()
            call.saveAs(file.downloadName)
            call.respond(LocalPathContent(file.content, ContentType.Application.OctetStream))
        }
        post("${localTitlePath("{key}")}/zip") {
            val key = checkNotNull(call.parameters["key"])
            val request = call.receiveJson<ZipRequest>(services.config.maxRequestBytes)
            val zip = storage {
                services.titleDownloads.prepareZip(call.signedIn.id, key, request.paths, request.without)
            } ?: return@post call.respondNotFound()
            call.respondJson(ZipAnswer.of(zip))
        }
        get("$TITLE_ZIPS_PATH/{id}") {
            val zip = services.titleDownloads.zip(call.signedIn.id, checkNotNull(call.parameters["id"]))
                ?: return@get call.respondNotFound()
            call.saveAs(zip.downloadName)
            call.respondBytesWriter(ContentType.Application.Zip) { zip.writeTo(this) }
        }
    }
}
