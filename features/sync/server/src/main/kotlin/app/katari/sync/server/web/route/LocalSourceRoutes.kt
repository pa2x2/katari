package app.katari.sync.server.web.route

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.RequestChecks
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.localsource.OWN_FILES_FIELD
import app.katari.sync.server.web.page.localsource.deleteLocalTitlePath
import app.katari.sync.server.web.page.localsource.localPicturePath
import app.katari.sync.server.web.page.localsource.respondLocalSource
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.form
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall
import io.ktor.server.http.content.LocalPathContent
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** The titles the signed-in person's devices keep in their account from the local source. */
internal fun Route.localSourceRoutes(services: SyncServices) {
    group("local source") {
        install(RequireSignIn)

        get(LOCAL_SOURCE_PATH) { call.respondLocalSourcePage(services) }
        get(localPicturePath("{sha256}")) {
            val sha256 = call.parameters["sha256"]?.takeIf(RequestChecks::isSha256) ?: return@get call.respondNotFound()
            val (path, type) = storage {
                services.files.download(call.signedIn.id, FileCategory.LOCAL_TITLE, sha256)
                    ?.let { path -> pictureTypeOf(path)?.let { path to it } }
            } ?: return@get call.respondNotFound()
            // Its address names its content, so the browser never has to ask for it again
            call.response.header(HttpHeaders.CacheControl, "private, max-age=$PICTURE_MAX_AGE_SECONDS, immutable")
            call.respond(LocalPathContent(path, type))
        }
        post(deleteLocalTitlePath("{key}")) {
            val key = checkNotNull(call.parameters["key"])
            val ownFilesToo = call.form[OWN_FILES_FIELD] != null
            val deleted = storage { services.localTitles.delete(call.signedIn.id, key, ownFilesToo) }
            if (deleted) {
                call.respondSeeOther(
                    Notice.LocalTitleDeleted.path(LOCAL_SOURCE_PATH),
                )
            } else {
                call.respondNotFound()
            }
        }
    }
}

private suspend fun ApplicationCall.respondLocalSourcePage(services: SyncServices) {
    val account = signedIn
    val page = storage {
        val takingPart = services.localTitles.devicesTakingPart(account.id)
        Triple(
            services.storage.accounts.summary(account.id),
            services.localTitles.list(account.id),
            services.devices.list(account.id).devices.filter { !it.backupsOnly && it.id in takingPart },
        )
    }
    respondLocalSource(checkNotNull(page.first), page.second, page.third)
}

private const val PICTURE_MAX_AGE_SECONDS = 365 * 24 * 60 * 60
