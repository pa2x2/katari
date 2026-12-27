package app.katari.sync.server.web.route

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.group
import app.katari.sync.server.localtitle.PictureFolderUpload
import app.katari.sync.server.localtitle.editor.TitleChanges
import app.katari.sync.server.localtitle.editor.TitleDraft
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.localsource.ADD_LOCAL_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.ARRANGE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.SAVE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.SaveAnswer
import app.katari.sync.server.web.page.localsource.editor.TITLE_UPLOADS_PATH
import app.katari.sync.server.web.page.localsource.editor.UploadAnswer
import app.katari.sync.server.web.page.localsource.editor.editorContent
import app.katari.sync.server.web.page.localsource.editor.respondTitleEditor
import app.katari.sync.server.web.page.localsource.localTitlePath
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.receiveJson
import app.katari.sync.server.web.request.respondJson
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receiveChannel
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put

/** The page a title of the local source is added or edited on, and what its script asks for. */
internal fun Route.titleEditorRoutes(services: SyncServices) {
    group("title editor") {
        install(RequireSignIn)

        get(ADD_LOCAL_TITLE_PATH) {
            call.respondTitleEditor(storage { services.editorContent(call.signedIn.id, title = null) })
        }
        get(localTitlePath("{key}")) {
            val content = storage {
                services.localTitles.find(call.signedIn.id, checkNotNull(call.parameters["key"]))
                    ?.let { services.editorContent(call.signedIn.id, it) }
            }
            if (content == null) call.respondNotFound() else call.respondTitleEditor(content)
        }
        post(ARRANGE_TITLE_PATH) {
            val draft = call.receiveJson<TitleDraft>(services.config.maxRequestBytes)
            call.respondJson(storage { services.titleArranging.arrange(call.signedIn.id, draft) })
        }
        put("$TITLE_UPLOADS_PATH/{id}") {
            val outcome = services.unnamedUploads.uploadPart(
                accountId = call.signedIn.id,
                category = FileCategory.LOCAL_TITLE,
                id = call.parameters["id"]?.takeIf(UPLOAD_ID::matches) ?: throw BadRequestException("Not an upload"),
                offset = call.byteCount("offset"),
                size = call.byteCount("size"),
                bytes = call.receiveChannel(),
                repack = PictureFolderUpload::pack.takeIf { call.request.queryParameters["folder"] != null },
            )
            call.respondJson(UploadAnswer.of(outcome, services.config.maxFileBytes))
        }
        post(SAVE_TITLE_PATH) {
            val changes = call.receiveJson<TitleChanges>(services.config.maxRequestBytes)
            call.respondJson(SaveAnswer.of(storage { services.titleSaving.save(call.signedIn.id, changes) }, changes))
        }
    }
}

private fun RoutingCall.byteCount(name: String): Long =
    request.queryParameters[name]?.toLongOrNull()?.takeIf { it >= 0 }
        ?: throw BadRequestException("A file's part needs a valid $name")

/** What the page makes up for each file it sends; it names a file of the server's. */
private val UPLOAD_ID = Regex("[0-9a-f]{32}")
