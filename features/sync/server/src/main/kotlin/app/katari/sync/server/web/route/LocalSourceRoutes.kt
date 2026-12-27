package app.katari.sync.server.web.route

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.RequestChecks
import app.katari.sync.server.http.group
import app.katari.sync.server.localtitle.DeletionOutcome
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.localsource.LocalSourceContent
import app.katari.sync.server.web.page.localsource.OWN_FILES_FIELD
import app.katari.sync.server.web.page.localsource.deleteLocalTitlePath
import app.katari.sync.server.web.page.localsource.importing.importsSummary
import app.katari.sync.server.web.page.localsource.localPicturePath
import app.katari.sync.server.web.page.localsource.localSourceDevices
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
            when (storage { services.localTitles.delete(call.signedIn.id, key, ownFilesToo) }) {
                DeletionOutcome.DELETED -> call.respondSeeOther(Notice.LocalTitleDeleted.path(LOCAL_SOURCE_PATH))
                DeletionOutcome.NO_TITLE -> call.respondNotFound()
                DeletionOutcome.MADE_BY_NEWER_APP ->
                    call.respondSeeOther(Notice.LocalTitleOfNewerApp.path(LOCAL_SOURCE_PATH))
            }
        }
    }
}

private suspend fun ApplicationCall.respondLocalSourcePage(services: SyncServices) {
    val account = signedIn
    val content = storage {
        LocalSourceContent(
            account = checkNotNull(services.storage.accounts.summary(account.id)),
            titles = services.localTitles.list(account.id),
            devices = services.localSourceDevices(account.id),
            imports = services.importsSummary(account.id)
                .takeIf { account.isAdmin && services.titleImports.folder?.isThere == true },
        )
    }
    respondLocalSource(content)
}

private const val PICTURE_MAX_AGE_SECONDS = 365 * 24 * 60 * 60
