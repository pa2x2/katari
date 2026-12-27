package app.katari.sync.server.web.route

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.RequestChecks
import app.katari.sync.server.http.group
import app.katari.sync.server.localtitle.PictureFolderUpload
import app.katari.sync.server.localtitle.UsedDetails
import app.katari.sync.server.localtitle.editor.DroppedFiles
import app.katari.sync.server.localtitle.editor.TitleChanges
import app.katari.sync.server.localtitle.editor.TitleDraft
import app.katari.sync.server.localtitle.editor.findTitles
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.localsource.adding.ADD_TITLES_PATH
import app.katari.sync.server.web.page.localsource.adding.FIND_TITLES_PATH
import app.katari.sync.server.web.page.localsource.adding.addTitlesContent
import app.katari.sync.server.web.page.localsource.adding.respondAddTitles
import app.katari.sync.server.web.page.localsource.editor.ARRANGE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.DescriptionAnswer
import app.katari.sync.server.web.page.localsource.editor.DescriptionLookUp
import app.katari.sync.server.web.page.localsource.editor.LINKED_PICTURE_PATH
import app.katari.sync.server.web.page.localsource.editor.LOOK_UP_DESCRIPTION_PATH
import app.katari.sync.server.web.page.localsource.editor.LOOK_UP_PATH
import app.katari.sync.server.web.page.localsource.editor.LinkedPicture
import app.katari.sync.server.web.page.localsource.editor.LookUp
import app.katari.sync.server.web.page.localsource.editor.LookUpAnswer
import app.katari.sync.server.web.page.localsource.editor.SAVE_TITLE_PATH
import app.katari.sync.server.web.page.localsource.editor.SaveAnswer
import app.katari.sync.server.web.page.localsource.editor.TITLE_UPLOADS_PATH
import app.katari.sync.server.web.page.localsource.editor.USED_DETAILS_PATH
import app.katari.sync.server.web.page.localsource.editor.UploadAnswer
import app.katari.sync.server.web.page.localsource.editor.respondTitlePage
import app.katari.sync.server.web.page.localsource.editor.titlePageContent
import app.katari.sync.server.web.page.localsource.localTitlePath
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.request.receiveJson
import app.katari.sync.server.web.request.respondJson
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.discard

/** The pages titles of the local source are added and changed on, and what their script asks for. */
internal fun Route.titleEditorRoutes(services: SyncServices) {
    group("title editor") {
        install(RequireSignIn)

        get(ADD_TITLES_PATH) {
            val canImport = call.signedIn.isAdmin && services.titleImports.folder?.isThere == true
            call.respondAddTitles(storage { services.addTitlesContent(call.signedIn.id, canImport) })
        }
        post(FIND_TITLES_PATH) {
            call.respondJson(findTitles(call.receiveJson<DroppedFiles>(services.config.maxRequestBytes)))
        }
        get(localTitlePath("{key}")) {
            val content = storage {
                services.localTitles.find(call.signedIn.id, checkNotNull(call.parameters["key"]))
                    ?.let { services.titlePageContent(call.signedIn.id, it) }
            }
            if (content == null) call.respondNotFound() else call.respondTitlePage(content)
        }
        post(ARRANGE_TITLE_PATH) {
            val draft = call.receiveJson<TitleDraft>(services.config.maxRequestBytes)
            call.respondJson(storage { services.titleArranging.arrange(call.signedIn.id, draft) })
        }
        put("$TITLE_UPLOADS_PATH/{id}") {
            val isPictureFolder = call.request.queryParameters["folder"] != null
            val addedTo = call.request.queryParameters["addedTo"]?.let { sha256 ->
                if (!RequestChecks.isSha256(sha256)) throw BadRequestException("Not a file")
                val chapter = services.files.download(call.signedIn.id, FileCategory.LOCAL_TITLE, sha256)
                if (chapter == null) {
                    // A browser still sending when the server hangs up may never see the answer
                    call.receiveChannel().discard()
                    return@put call.respondJson(UploadAnswer.LACKS_CHAPTER)
                }
                chapter
            }
            val outcome = services.unnamedUploads.uploadPart(
                accountId = call.signedIn.id,
                category = FileCategory.LOCAL_TITLE,
                id = call.parameters["id"]?.takeIf(UPLOAD_ID::matches) ?: throw BadRequestException("Not an upload"),
                offset = call.byteCount("offset"),
                size = call.byteCount("size"),
                bytes = call.receiveChannel(),
                repack = if (isPictureFolder) {
                    { upload, pack -> PictureFolderUpload.pack(upload, pack, addedTo) }
                } else {
                    null
                },
            )
            call.respondJson(UploadAnswer.of(outcome, services.config.maxFileBytes))
        }
        post(LINKED_PICTURE_PATH) {
            val linked = call.receiveJson<LinkedPicture>(services.config.maxRequestBytes)
            val picture = services.linkedPictures.get(linked.address)
            when (val type = picture?.let(::pictureTypeOf)) {
                null -> call.respond(HttpStatusCode.NotFound)
                else -> call.respondBytes(picture, type)
            }
        }
        services.titleLookUp?.let { lookUp ->
            post(LOOK_UP_PATH) {
                val asked = call.receiveJson<LookUp>(services.config.maxRequestBytes)
                call.respondJson(LookUpAnswer(lookUp.find(asked.type, asked.words)))
            }
            post(LOOK_UP_DESCRIPTION_PATH) {
                val asked = call.receiveJson<DescriptionLookUp>(services.config.maxRequestBytes)
                call.respondJson(DescriptionAnswer(lookUp.describe(asked.type, asked.id)))
            }
        }
        get(USED_DETAILS_PATH) {
            call.respondJson(UsedDetails.of(storage { services.localTitles.list(call.signedIn.id) }))
        }
        post(SAVE_TITLE_PATH) {
            val changes = call.receiveJson<TitleChanges>(services.config.maxRequestBytes)
            call.respondJson(SaveAnswer.of(storage { services.titleSaving.save(call.signedIn.id, changes) }))
        }
    }
}

private fun RoutingCall.byteCount(name: String): Long =
    request.queryParameters[name]?.toLongOrNull()?.takeIf { it >= 0 }
        ?: throw BadRequestException("A file's part needs a valid $name")

/** What the page makes up for each file it sends; it names a file of the server's. */
private val UPLOAD_ID = Regex("[0-9a-f]{32}")
