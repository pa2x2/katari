package app.katari.backup.googledrive.api

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.channels.Channels

/**
 * The few Drive v3 calls backups need, made with [accessToken]. A call whose token Drive turns down is made once more
 * with a fresh one from [freshToken].
 */
internal class GoogleDriveApi(
    private val context: PlatformContext,
    private val http: OkHttpClient,
    private val accessToken: suspend () -> String,
    private val freshToken: suspend () -> String,
) {
    /** The signed-in account's address. */
    suspend fun accountAddress(): String {
        val url = DRIVE.newBuilder().addPathSegments("about").addQueryParameter("fields", "user(emailAddress)").build()
        return call<About>(Request.Builder().url(url)).user.emailAddress
    }

    suspend fun file(id: String): DriveFile = call(Request.Builder().url(fileUrl(id, FILE_FIELDS)))

    /** Every file matching [query], in Drive's query language. */
    suspend fun list(query: String): List<DriveFile> {
        val files = mutableListOf<DriveFile>()
        var page: String? = null
        do {
            val url = FILES.newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("spaces", "drive")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("fields", "nextPageToken,files($FILE_FIELDS)")
                .apply { page?.let { addQueryParameter("pageToken", it) } }
                .build()
            val listed = call<FileList>(Request.Builder().url(url))
            files += listed.files
            page = listed.nextPageToken
        } while (page != null)
        return files
    }

    /** A new folder named [name] in [parent], or in My Drive when null. */
    suspend fun createFolder(name: String, parent: String?, properties: Map<String, String>): DriveFile {
        val metadata = metadata(name, parent, properties) { put("mimeType", FOLDER_TYPE) }
        val url = FILES.newBuilder().addQueryParameter("fields", FILE_FIELDS).build()
        return call(Request.Builder().url(url).post(metadata.toRequestBody(JSON_TYPE)))
    }

    suspend fun rename(id: String, name: String): DriveFile {
        val body = buildJsonObject { put("name", name) }.toString().toRequestBody(JSON_TYPE)
        return call(Request.Builder().url(fileUrl(id, FILE_FIELDS)).patch(body))
    }

    suspend fun delete(id: String) {
        send(Request.Builder().url(fileUrl(id, null)).delete()).close()
    }

    /** Writes the content of the file [id] into [target]. */
    suspend fun download(id: String, target: File) {
        val url = fileUrl(id, null).newBuilder().addQueryParameter("alt", "media").build()
        send(Request.Builder().url(url)).use { response ->
            withContext(Dispatchers.IO) {
                target.outputStream().use { output -> response.body.byteStream().use { it.copyTo(output) } }
            }
        }
    }

    /**
     * Uploads [file] as [name] into [parent] in a resumable session, so a connection lost on the way picks up where it
     * stopped instead of sending the whole file again.
     */
    suspend fun upload(file: File, name: String, parent: String, properties: Map<String, String>): DriveFile {
        val size = file.length()
        val start = UPLOAD.newBuilder()
            .addQueryParameter("uploadType", "resumable")
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val session = send(
            Request.Builder().url(start)
                .header("X-Upload-Content-Type", BACKUP_TYPE.toString())
                .header("X-Upload-Content-Length", size.toString())
                .post(metadata(name, parent, properties).toRequestBody(JSON_TYPE)),
        ).use { it.header("Location") ?: throw IOException("Google Drive gave no upload address") }.toHttpUrl()

        var sent = 0L
        var attempt = 1
        while (true) {
            try {
                val part = Request.Builder().url(session)
                    .header("Content-Range", if (size == 0L) "bytes */0" else "bytes $sent-${size - 1}/$size")
                    .put(FilePart(file, sent))
                return send(part).use { json.decodeFromString(it.body.string()) }
            } catch (e: IOException) {
                if (attempt++ == UPLOAD_ATTEMPTS) throw e
                when (val status = uploadStatus(session, size)) {
                    is UploadStatus.Done -> return status.file
                    is UploadStatus.Partial -> sent = status.received
                }
            }
        }
    }

    /** Where a resumable upload stands: Drive answers a status query with the "Range" it has, or the finished file. */
    private suspend fun uploadStatus(session: HttpUrl, size: Long): UploadStatus {
        val query = Request.Builder().url(session)
            .header("Content-Range", "bytes */$size")
            .put(ByteArray(0).toRequestBody())
            .build()
        return http.newCall(query).await().use { response ->
            when {
                response.isSuccessful -> UploadStatus.Done(json.decodeFromString(response.body.string()))
                response.code == RESUME_INCOMPLETE -> UploadStatus.Partial(
                    response.header("Range")?.substringAfterLast('-')?.toLongOrNull()?.plus(1) ?: 0L,
                )
                else -> throw IOException("The upload can't go on (${response.code})")
            }
        }
    }

    private sealed interface UploadStatus {
        class Done(val file: DriveFile) : UploadStatus
        class Partial(val received: Long) : UploadStatus
    }

    private suspend inline fun <reified T> call(request: Request.Builder): T =
        send(request).use { json.decodeFromString(it.body.string()) }

    /** Sends [request], with a fresh token once when Drive turns the first one down. */
    private suspend fun send(request: Request.Builder): Response {
        val first = http.newCall(request.header("Authorization", "Bearer ${accessToken()}").build()).await()
        val response = if (first.code == UNAUTHORIZED) {
            first.close()
            http.newCall(request.header("Authorization", "Bearer ${freshToken()}").build()).await()
        } else {
            first
        }
        if (response.isSuccessful) return response
        val body = response.use { it.body.string() }
        throw failure(response.code, body)
    }

    private fun failure(status: Int, body: String): Exception {
        val error = runCatching { json.decodeFromString<ErrorAnswer>(body).error }.getOrNull()
        val reasons = error?.errors.orEmpty().map { it.reason }
        val message = error?.message ?: context.stringResource(MR.strings.google_drive_answered, status)
        return when {
            status == UNAUTHORIZED -> DriveFailure.Unauthorized(
                context.stringResource(MR.strings.google_drive_access_removed),
            )
            status == 404 -> DriveFailure.NotFound(context.stringResource(MR.strings.google_drive_not_found))
            "storageQuotaExceeded" in reasons -> DriveFailure.Full(context.stringResource(MR.strings.google_drive_full))
            status == 429 || status >= 500 || reasons.any { it in RATE_LIMITS } -> DriveFailure.Busy(message)
            else -> DriveFailure.Refused(status, message)
        }
    }

    private fun fileUrl(id: String, fields: String?): HttpUrl = FILES.newBuilder()
        .addPathSegment(id)
        .apply { fields?.let { addQueryParameter("fields", it) } }
        .build()

    private fun metadata(
        name: String,
        parent: String?,
        properties: Map<String, String>,
        extra: JsonObjectBuilder.() -> Unit = {},
    ): String = buildJsonObject {
        put("name", name)
        parent?.let { putJsonArray("parents") { add(JsonPrimitive(it)) } }
        putJsonObject("appProperties") { properties.forEach { (key, value) -> put(key, value) } }
        extra()
    }.toString()

    /** [file] from [offset] to its end, read when OkHttp sends it. */
    private class FilePart(private val file: File, private val offset: Long) : RequestBody() {
        override fun contentType() = BACKUP_TYPE
        override fun contentLength(): Long = file.length() - offset
        override fun writeTo(sink: BufferedSink) {
            RandomAccessFile(file, "r").use { access ->
                access.seek(offset)
                Channels.newInputStream(access.channel).source().use(sink::writeAll)
            }
        }
    }

    @Serializable
    private class About(val user: User) {
        @Serializable
        class User(val emailAddress: String)
    }

    @Serializable
    private class FileList(val files: List<DriveFile> = emptyList(), val nextPageToken: String? = null)

    @Serializable
    private class ErrorAnswer(val error: Error) {
        @Serializable
        class Error(val message: String? = null, val errors: List<Reason> = emptyList())

        @Serializable
        class Reason(val reason: String = "")
    }

    companion object {
        const val FOLDER_TYPE = "application/vnd.google-apps.folder"

        private val DRIVE = "https://www.googleapis.com/drive/v3".toHttpUrl()
        private val FILES = DRIVE.newBuilder().addPathSegment("files").build()
        private val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files".toHttpUrl()
        private const val FILE_FIELDS = "id,name,size,createdTime,trashed,parents,appProperties"
        private val JSON_TYPE = "application/json; charset=UTF-8".toMediaType()
        private val BACKUP_TYPE = "application/octet-stream".toMediaType()
        private const val UNAUTHORIZED = 401
        private const val RESUME_INCOMPLETE = 308
        private const val UPLOAD_ATTEMPTS = 3
        private val RATE_LIMITS = setOf("rateLimitExceeded", "userRateLimitExceeded", "backendError")
        private val json = Json { ignoreUnknownKeys = true }
    }
}
