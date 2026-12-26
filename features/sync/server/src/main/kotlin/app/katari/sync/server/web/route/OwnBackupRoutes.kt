package app.katari.sync.server.web.route

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.server.SyncServices
import app.katari.sync.server.backup.BackupOutcome
import app.katari.sync.server.http.group
import app.katari.sync.server.storage.storage
import app.katari.sync.server.web.page.ACCOUNT_BACKUPS_PATH
import app.katari.sync.server.web.page.ACCOUNT_PATH
import app.katari.sync.server.web.page.BACKUP_FILE_FIELD
import app.katari.sync.server.web.page.FailedForm
import app.katari.sync.server.web.page.FormError
import app.katari.sync.server.web.page.FormMessages
import app.katari.sync.server.web.page.Notice
import app.katari.sync.server.web.page.UPLOAD_BACKUP_FORM
import app.katari.sync.server.web.page.respondNotFound
import app.katari.sync.server.web.page.setName
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.http.content.LocalPathContent
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The signed-in person's backups on their page: downloading, deleting and uploading them (D015). */
internal fun Route.ownBackupRoutes(services: SyncServices) {
    group("own backups") {
        install(RequireSignIn)

        get("$ACCOUNT_BACKUPS_PATH/{id}") {
            val backup = call.ownBackup(services) ?: return@get call.respondNotFound()
            val path = storage { services.backups.download(call.signedIn.id, backup.id) }
                ?: return@get call.respondNotFound()
            call.response.header(
                HttpHeaders.ContentDisposition,
                ContentDisposition.Attachment
                    .withParameter(ContentDisposition.Parameters.FileName, backup.fileName)
                    .toString(),
            )
            call.respond(LocalPathContent(path, ContentType.Application.OctetStream))
        }
        post("$ACCOUNT_BACKUPS_PATH/{id}/delete") {
            val id = call.parameters["id"]?.toLongOrNull() ?: return@post call.respondNotFound()
            val deleted = storage { services.backups.delete(call.signedIn.id, id) }
            if (deleted) call.respondSeeOther(Notice.BackupDeleted.path(ACCOUNT_PATH)) else call.respondNotFound()
        }
        // A failed upload leaves its address in the browser, which opened again shows the page it's on
        get(ACCOUNT_BACKUPS_PATH) { call.respondSeeOther(ACCOUNT_PATH) }
        post(ACCOUNT_BACKUPS_PATH) {
            val maxBytes = services.config.maxBackupBytes
            val tooLarge = FormMessages.backupTooLarge(maxBytes)
            // The form's length bounds every part in it. The parser's limit has to stay above the file's, or it fails
            // reading ahead before the upload can refuse the file as too large.
            val maxFormBytes = maxBytes.coerceAtMost(Long.MAX_VALUE - FORM_OVERHEAD_BYTES) + FORM_OVERHEAD_BYTES
            val formBytes = call.request.contentLength() ?: maxFormBytes
            if (formBytes > maxFormBytes) {
                return@post call.respondUploadFailed(services, tooLarge, HttpStatusCode.PayloadTooLarge)
            }
            val parts = call.receiveMultipart(formFieldLimit = formBytes)
            while (true) {
                val part = parts.readPart() ?: return@post call.respondUploadFailed(
                    services,
                    FormMessages.NO_BACKUP_FILE,
                    HttpStatusCode.BadRequest,
                )
                try {
                    if (part !is PartData.FileItem || part.name != BACKUP_FILE_FIELD) continue
                    return@post when (services.backups.upload(call.signedIn.id, part.provider())) {
                        is BackupOutcome.Added -> call.respondSeeOther(Notice.BackupUploaded.path(ACCOUNT_PATH))
                        BackupOutcome.TooLarge ->
                            call.respondUploadFailed(services, tooLarge, HttpStatusCode.PayloadTooLarge)
                        BackupOutcome.CutOff -> call.respondUploadFailed(
                            services,
                            FormMessages.NO_BACKUP_FILE,
                            HttpStatusCode.BadRequest,
                        )
                        BackupOutcome.StorageFull -> call.respondUploadFailed(
                            services,
                            FormMessages.STORAGE_FULL,
                            HttpStatusCode.InsufficientStorage,
                        )
                    }
                } finally {
                    part.release()
                }
            }
        }
    }
}

/** My account again, with the upload's [message] above its form. */
private suspend fun ApplicationCall.respondUploadFailed(
    services: SyncServices,
    message: String,
    status: HttpStatusCode,
) = respondOwnAccountPage(services, FailedForm(UPLOAD_BACKUP_FORM, FormError(message)), status)

private suspend fun ApplicationCall.ownBackup(services: SyncServices): AccountBackup? {
    val id = parameters["id"]?.toLongOrNull() ?: return null
    return storage { services.backups.list(signedIn.id) }.find { it.id == id }
}

/**
 * The name a downloaded backup is saved under, naming its set and when it was made: "katari_Pixel-6a_2026-11-30_09-10
 * .tachibk". Unlike the names Katari gives its own backups, so an app finding it in its backup folder never prunes it.
 */
private val AccountBackup.fileName: String
    get() {
        val made = FILE_TIME.format(Instant.ofEpochMilli(madeAtMillis).atZone(ZoneId.systemDefault()))
        val set = setName.replace(UNSAFE_IN_NAME, "-").trim('-').ifEmpty { "backup" }
        return "katari_${set}_$made.tachibk"
    }

/** Room in an upload form for its boundaries and the file part's headers, beside the file. */
private const val FORM_OVERHEAD_BYTES = 64L * 1024

private val FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm", Locale.ENGLISH)
private val UNSAFE_IN_NAME = Regex("[^A-Za-z0-9]+")
