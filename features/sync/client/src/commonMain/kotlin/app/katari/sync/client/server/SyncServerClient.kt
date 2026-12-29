package app.katari.sync.client.server

import app.katari.sync.client.file.local.READ_BYTES
import app.katari.sync.protocol.account.RedeemInviteRequest
import app.katari.sync.protocol.account.RedeemResetCodeRequest
import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.backup.AccountBackups
import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.device.DeviceSyncingRequest
import app.katari.sync.protocol.device.LinkCode
import app.katari.sync.protocol.device.LinkCodeAccount
import app.katari.sync.protocol.device.LinkCodeAccountRequest
import app.katari.sync.protocol.device.LinkedDevices
import app.katari.sync.protocol.device.PasswordSignIn
import app.katari.sync.protocol.device.RegisterDeviceRequest
import app.katari.sync.protocol.device.RegisterDeviceResponse
import app.katari.sync.protocol.device.RevokeDeviceRequest
import app.katari.sync.protocol.error.SyncError
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileClaimRequest
import app.katari.sync.protocol.file.FileClaimResponse
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.protocol.file.FileUploadProgress
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.message.FetchMessagesRequest
import app.katari.sync.protocol.message.MessagePage
import app.katari.sync.protocol.message.SendMessageRequest
import app.katari.sync.protocol.message.SendMessageResponse
import app.katari.sync.protocol.pull.GroupRecords
import app.katari.sync.protocol.pull.GroupRequest
import app.katari.sync.protocol.pull.KindsPage
import app.katari.sync.protocol.pull.KindsRequest
import app.katari.sync.protocol.pull.PullPage
import app.katari.sync.protocol.pull.PullRequest
import app.katari.sync.protocol.push.PushRequest
import app.katari.sync.protocol.push.PushResponse
import app.katari.sync.protocol.server.ServerInfo
import app.katari.sync.protocol.snapshot.SnapshotInfo
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.serializer
import logcat.LogPriority
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import okio.GzipSink
import okio.buffer
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.IOException

/**
 * Every call of the protocol to the server at [server], as the device whose [token] it is (null before
 * the device has one). Bodies are protobuf, request bodies larger than [COMPRESS_FROM] go gzipped, and OkHttp asks
 * for and unpacks gzipped answers itself. Every call but [info] carries the protocol version, the newest the server
 * is known to speak ([SpokenVersions]). Files and backups travel as raw bytes. Each kind of call has its own time limits ([SyncTransports]).
 *
 * Each call returns the server's answer or throws a [SyncFailure].
 */
class SyncServerClient internal constructor(
    private val transports: SyncTransports,
    private val versions: SpokenVersions,
    val server: HttpUrl,
    private val token: String?,
) {
    private val firstAnswer = CompletableDeferred<Unit>()

    // Halved for as long as a proxy in front of the server refuses a part, and kept for the files after it
    @Volatile
    private var partBytes = SyncHttp.MAX_PART_BYTES

    /**
     * Whether the sync server has answered any call made through this client with a body in its protocol, what was
     * asked for or a refusal; a page in its place, such as a proxy's or a network portal's, doesn't count, nor do a
     * file's bytes or an answer with no body.
     */
    val answered: Boolean get() = firstAnswer.isCompleted

    /** Returns once the sync server has answered a call made through this client, as [answered] counts answers. */
    suspend fun awaitAnswer() = firstAnswer.await()

    /** Whether the server knows files of [category]; one that doesn't can't read a call that names any. */
    fun takes(category: FileCategory): Boolean = category.since <= versions.of(server)

    suspend fun info(): ServerInfo = call<ServerInfo>(get(SyncHttp.INFO, versioned = false))
        .also { versions.heard(server, it.protocolVersions) }

    suspend fun signIn(device: DeviceDescription, username: String, password: String): RegisterDeviceResponse =
        call(post(SyncHttp.REGISTER, RegisterDeviceRequest(device, password = PasswordSignIn(username, password))))

    suspend fun redeemLinkCode(device: DeviceDescription, code: String): RegisterDeviceResponse =
        call(post(SyncHttp.REGISTER, RegisterDeviceRequest(device, linkCode = code)))

    /**
     * What [code] is, a link code, an invite or a reset code, and the account a link code joins or a reset code sets
     * the password of, leaving the code to be used.
     */
    suspend fun lookUpCode(code: String): LinkCodeAccount = call(
        post(SyncHttp.LINK_CODE_ACCOUNT, LinkCodeAccountRequest(code, alsoInvites = true, alsoResetCodes = true)),
    )

    suspend fun redeemInvite(
        device: DeviceDescription,
        code: String,
        username: String,
        password: String,
    ): RegisterDeviceResponse = call(
        post(SyncHttp.REDEEM_INVITE, RedeemInviteRequest(device, code, username, password)),
    )

    suspend fun redeemResetCode(device: DeviceDescription, code: String, password: String): RegisterDeviceResponse =
        call(post(SyncHttp.REDEEM_RESET_CODE, RedeemResetCodeRequest(device, code, password)))

    suspend fun devices(): LinkedDevices = call(get(SyncHttp.DEVICES))

    suspend fun createLinkCode(): LinkCode = call(postEmpty(SyncHttp.LINK_CODE))

    /** False when the account has no such device left to remove. */
    suspend fun revoke(device: DeviceId): Boolean {
        val request = post(SyncHttp.REVOKE, RevokeDeviceRequest(device))
        return execute(request) { response ->
            when {
                response.isSuccessful -> true
                response.code == HTTP_NOT_FOUND -> false
                else -> throw failureOf(response)
            }
        }
    }

    /** Tells the server whether this device syncs or only keeps backups; a server older than backups has no say. */
    suspend fun setSyncing(syncs: Boolean) {
        execute(post(SyncHttp.SYNCING, DeviceSyncingRequest(syncs))) { response ->
            if (!response.isSuccessful && response.code != HTTP_NOT_FOUND) throw failureOf(response)
        }
    }

    suspend fun push(request: PushRequest): PushResponse = call(post(SyncHttp.PUSH, request))

    suspend fun pull(request: PullRequest): PullPage = call(post(SyncHttp.PULL, request), transports.pages)

    suspend fun group(group: String, after: Long = 0): GroupRecords =
        call(post(SyncHttp.GROUP, GroupRequest(group, after)), transports.pages)

    suspend fun kinds(kinds: List<String>, after: Long): KindsPage =
        call(post(SyncHttp.KINDS, KindsRequest(kinds, after)), transports.pages)

    suspend fun snapshot(): SnapshotInfo = call(get(SyncHttp.SNAPSHOT))

    /** Claims [files], in as many calls as that takes, for records about to be pushed. Returns those the server lacks. */
    suspend fun claimFiles(files: Collection<FileReference>): FileClaimResponse {
        val answers = files.chunked(CLAIM_CHUNK).ifEmpty { listOf(emptyList()) }
            .map { call<FileClaimResponse>(post(SyncHttp.FILE_CLAIM, FileClaimRequest(it))) }
        return FileClaimResponse(answers.flatMap { it.missing }, answers.last().storageLeft)
    }

    /**
     * Uploads [source] as [file] in parts ([SyncHttp.filePartsPath]), from where an earlier upload of it got to. A
     * proxy in front of the server may refuse parts this large, with its own error page rather than a sync error, so
     * they get smaller until it lets one through. [onReceived] hears how many bytes of it the server has.
     */
    suspend fun uploadFile(
        file: FileReference,
        source: UploadSource,
        onReceived: (Long) -> Unit = {},
    ): UploadResult {
        if (versions.of(server) < PARTS_SINCE) return uploadWhole(file, source)
        var received = 0L
        // One of several parts may be there in part already, which an empty part asks
        var length = if (file.size > partBytes) 0 else file.size
        while (true) {
            if (source.length() != file.size) return UploadResult.CHANGED
            val answer = try {
                uploadPart(file, source, received, length)
            } catch (e: UnreadableUploadException) {
                logcat(LogPriority.WARN, e) { "A file can't be read for its upload" }
                return UploadResult.UNREADABLE
            }
            when (answer) {
                is PartAnswer.Received -> {
                    if (answer.bytes == file.size) return UploadResult.STORED
                    val isPast = answer.bytes !in 0..file.size
                    val stoodStill = length > 0 && answer.bytes == received
                    if (isPast || stoodStill) throw SyncFailure.NotASyncServer(HTTP_OK)
                    received = answer.bytes
                    onReceived(received)
                }
                is PartAnswer.Ended -> return answer.result
                PartAnswer.PartTooLarge -> {
                    if (length <= MIN_PART_BYTES) return UploadResult.TOO_LARGE
                    partBytes = maxOf(length / 2, MIN_PART_BYTES)
                }
            }
            length = minOf(partBytes, file.size - received)
        }
    }

    private suspend fun uploadWhole(file: FileReference, source: UploadSource): UploadResult {
        if (source.length() != file.size) return UploadResult.CHANGED
        val request = authorized(
            Request.Builder().url(
                url(SyncHttp.filePath(file.category, file.sha256)),
            ).put(FilePart(source, 0, file.size)),
        ).build()
        return try {
            execute(request, transports.files) { response ->
                when {
                    response.isSuccessful -> UploadResult.STORED
                    isSyncBody(response) -> throw failureOf(response)
                    response.code == HTTP_BAD_REQUEST -> UploadResult.CHANGED
                    response.code == HTTP_TOO_LARGE -> UploadResult.TOO_LARGE
                    else -> throw SyncFailure.NotASyncServer(response.code)
                }
            }
        } catch (e: UnreadableUploadException) {
            logcat(LogPriority.WARN, e) { "A file can't be read for its upload" }
            UploadResult.UNREADABLE
        }
    }

    private suspend fun uploadPart(
        file: FileReference,
        source: UploadSource,
        offset: Long,
        length: Long,
    ): PartAnswer {
        val url = url(SyncHttp.filePartsPath(file.category, file.sha256)).newBuilder()
            .addQueryParameter(SyncHttp.PART_OFFSET, offset.toString())
            .addQueryParameter(SyncHttp.FILE_SIZE, file.size.toString())
            .build()
        val request = authorized(Request.Builder().url(url).put(FilePart(source, offset, length))).build()
        return execute(request, transports.files) { response ->
            when {
                response.isSuccessful -> PartAnswer.Received(
                    decode(FileUploadProgress.serializer(), response)?.received
                        ?: throw SyncFailure.NotASyncServer(response.code),
                )
                isSyncBody(response) -> {
                    val failure = failureOf(response)
                    when ((failure as? SyncFailure.Refused)?.reason) {
                        Refusal.FileTooLarge -> PartAnswer.Ended(UploadResult.TOO_LARGE)
                        Refusal.StorageFull -> PartAnswer.Ended(UploadResult.STORAGE_FULL)
                        else -> throw failure
                    }
                }
                response.code == HTTP_BAD_REQUEST -> PartAnswer.Ended(UploadResult.CHANGED)
                response.code == HTTP_TOO_LARGE -> PartAnswer.PartTooLarge
                else -> throw SyncFailure.NotASyncServer(response.code)
            }
        }
    }

    private sealed interface PartAnswer {
        class Received(val bytes: Long) : PartAnswer

        class Ended(val result: UploadResult) : PartAnswer

        /** For a proxy in front of the server. */
        data object PartTooLarge : PartAnswer
    }

    /**
     * Downloads [file] into [target], from where what [target] holds of it ends; false when the server has no such
     * file. The bytes are not checked here. [onReceived] hears how many of them [target] holds.
     */
    suspend fun downloadFile(
        file: FileReference,
        target: DownloadTarget,
        onReceived: (Long) -> Unit = {},
    ): Boolean {
        val held = target.length()
        if (held > 0 && held == file.size) return true
        val request = fileRequest(file.category, file.sha256).newBuilder()
        if (held in 1..<file.size) request.header(RANGE, "bytes=$held-")
        return execute(request.build(), transports.files) { response -> readInto(response, target, onReceived) }
    }

    /** What asks for a file with the bytes in the answer's body as they are. */
    fun fileRequest(category: FileCategory, sha256: String): Request =
        authorized(Request.Builder().url(url(SyncHttp.filePath(category, sha256))).get()).build()

    suspend fun backups(): AccountBackups = call(get(SyncHttp.BACKUPS))

    /**
     * Adds [source] to this device's set of backups, which the server then trims to its newest [keep]. Null when the
     * server takes no backup that large.
     */
    suspend fun uploadBackup(
        source: File,
        kind: BackupKind,
        madeAtMillis: Long,
        profiles: Int,
        keep: Int,
    ): AccountBackup? {
        val url = url(SyncHttp.BACKUPS).newBuilder()
            .addQueryParameter(SyncHttp.BACKUP_KIND, kind.name)
            .addQueryParameter(SyncHttp.BACKUP_MADE_AT, madeAtMillis.toString())
            .addQueryParameter(SyncHttp.BACKUP_PROFILES, profiles.toString())
            .addQueryParameter(SyncHttp.BACKUP_KEEP, keep.toString())
            .build()
        val request = authorized(Request.Builder().url(url).put(source.asRequestBody(FileBytes))).build()
        return execute(request, transports.files) { response ->
            when {
                response.isSuccessful ->
                    decode(AccountBackup.serializer(), response) ?: throw SyncFailure.NotASyncServer(response.code)
                isSyncBody(response) -> throw failureOf(response)
                response.code == HTTP_TOO_LARGE -> null
                else -> throw SyncFailure.NotASyncServer(response.code)
            }
        }
    }

    /** Downloads the backup [id] into [target]; false when the account has no such backup. */
    suspend fun downloadBackup(id: Long, target: File): Boolean {
        val request = authorized(Request.Builder().url(url(SyncHttp.backupPath(id))).get()).build()
        return execute(request, transports.files) { response -> readInto(response, target.asDownloadTarget()) }
    }

    /** False when the account has no such backup. */
    suspend fun deleteBackup(id: Long): Boolean {
        val request = authorized(Request.Builder().url(url(SyncHttp.backupPath(id))).delete()).build()
        return execute(request) { response ->
            when {
                response.isSuccessful -> true
                response.code == HTTP_NOT_FOUND -> false
                else -> throw failureOf(response)
            }
        }
    }

    /** Null when [SendMessageRequest.to] is no longer a device of the account. */
    suspend fun sendMessage(request: SendMessageRequest): SendMessageResponse? =
        execute(post(SyncHttp.SEND_MESSAGE, request)) { response ->
            when {
                response.isSuccessful ->
                    decode(SendMessageResponse.serializer(), response)
                        ?: throw SyncFailure.NotASyncServer(response.code)
                response.code == HTTP_NOT_FOUND -> null
                else -> throw failureOf(response)
            }
        }

    /** One that waits for a message ([FetchMessagesRequest.waitMillis]) is held open as long as a page of records. */
    suspend fun fetchMessages(request: FetchMessagesRequest): MessagePage = call(
        post(SyncHttp.FETCH_MESSAGES, request),
        if (request.waitMillis > 0) transports.pages else transports.calls,
    )

    /** Opens the live channel ([LiveChannel]); its frames and its end go to [listener]. */
    internal fun live(listener: LiveChannel.Listener): LiveChannel {
        // OkHttp turns http and https into ws and wss itself.
        val request = authorized(Request.Builder().url(url(SyncHttp.LIVE)), versioned = true).build()
        return LiveChannel(transports.calls, request, listener)
    }

    private inline fun <reified T> post(path: String, message: T): Request {
        val bytes = ProtoBuf.encodeToByteArray(serializer<T>(), message)
        val builder = Request.Builder().url(url(path))
        if (bytes.size < COMPRESS_FROM) {
            builder.post(bytes.toRequestBody(PROTOBUF))
        } else {
            val gzipped = Buffer().also { buffer -> GzipSink(buffer).buffer().use { it.write(bytes) } }
            builder.post(gzipped.readByteArray().toRequestBody(PROTOBUF)).header(CONTENT_ENCODING, "gzip")
        }
        return authorized(builder, versioned = true).build()
    }

    private fun postEmpty(path: String): Request =
        authorized(Request.Builder().url(url(path)).post(ByteArray(0).toRequestBody()), versioned = true).build()

    private fun get(path: String, versioned: Boolean = true): Request =
        authorized(Request.Builder().url(url(path)).get(), versioned).build()

    private fun authorized(builder: Request.Builder, versioned: Boolean = true): Request.Builder = builder.apply {
        if (versioned) header(SyncHttp.PROTOCOL_VERSION_HEADER, versions.of(server).toString())
        token?.let { header(AUTHORIZATION, "Bearer $it") }
    }

    // The server's address may carry a path of its own, as behind a reverse proxy that serves it under one.
    private fun url(path: String): HttpUrl = server.newBuilder().addPathSegments(path.removePrefix("/")).build()

    private suspend inline fun <reified T> call(
        request: Request,
        client: OkHttpClient = transports.calls,
    ): T = execute(request, client) { response ->
        if (!response.isSuccessful) throw failureOf(response)
        decode(serializer<T>(), response) ?: throw SyncFailure.NotASyncServer(response.code)
    }

    /** Makes the call, and once more in the server's own version when it refuses this app's as newer than it speaks. */
    private suspend fun <T> execute(
        request: Request,
        client: OkHttpClient = transports.calls,
        read: (Response) -> T,
    ): T {
        val version = request.header(SyncHttp.PROTOCOL_VERSION_HEADER)?.toInt() ?: return send(request, client, read)
        try {
            return send(request, client, read).also { versions.taken(server, version) }
        } catch (e: SyncFailure.Refused) {
            val supported = e.error.supportedVersions
            if (e.reason !is Refusal.Incompatible || supported == null) throw e
            versions.heard(server, supported)
            val spoken = versions.of(server)
            if (spoken == version) throw e
            val again = request.newBuilder().header(SyncHttp.PROTOCOL_VERSION_HEADER, spoken.toString()).build()
            return send(again, client, read)
        }
    }

    private suspend fun <T> send(request: Request, client: OkHttpClient, read: (Response) -> T): T {
        val call = client.newCall(request)
        val response = try {
            call.await()
        } catch (e: UnreadableUploadException) {
            throw e
        } catch (e: IOException) {
            throw SyncFailure.Unreachable(e)
        }
        if (isSyncBody(response)) firstAnswer.complete(Unit)
        return coroutineScope {
            // A caller cut short, such as a run when the device leaves its account, stops reading at once rather than
            // once a page or a file has come in full: the blocking read ends only when the call is cancelled
            var finished = false
            val cutOff = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    if (!finished) call.cancel()
                }
            }
            try {
                withContext(Dispatchers.IO) {
                    response.use {
                        try {
                            read(it)
                        } catch (e: IOException) {
                            throw SyncFailure.Unreachable(e)
                        }
                    }
                }.also { finished = true }
            } finally {
                cutOff.cancel()
            }
        }
    }

    /**
     * Writes the raw bytes [response] answers into [target], after what it holds when they are the rest of a file;
     * false when the server has no such file.
     */
    private fun readInto(response: Response, target: DownloadTarget, onReceived: (Long) -> Unit = {}): Boolean = when {
        response.isSuccessful -> {
            val goesOn = response.code == HTTP_PARTIAL_CONTENT
            var received = if (goesOn) target.length() else 0
            target.open(append = goesOn).buffered(READ_BYTES).use { output ->
                val source = response.body.byteStream()
                val buffer = ByteArray(READ_BYTES)
                while (true) {
                    val read = source.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    received += read
                    onReceived(received)
                }
            }
            true
        }
        isSyncBody(response) -> throw failureOf(response)
        response.code == HTTP_NOT_FOUND -> false
        else -> throw SyncFailure.NotASyncServer(response.code)
    }

    /** Whether [response] carries a body in the sync protocol, never a file's bytes or a page in the server's place. */
    private fun isSyncBody(response: Response): Boolean = response.body.contentType()
        ?.let { "${it.type}/${it.subtype}" == SyncHttp.CONTENT_TYPE } == true

    private fun failureOf(response: Response): SyncFailure {
        val error = decode(SyncError.serializer(), response) ?: return SyncFailure.NotASyncServer(response.code)
        return SyncFailure.Refused(error, withToken = token != null)
    }

    /** The protobuf body of [response], or null when it isn't one, such as a proxy's error page. */
    private fun <T> decode(serializer: KSerializer<T>, response: Response): T? {
        val type = response.body.contentType()
        if (type == null || "${type.type}/${type.subtype}" != SyncHttp.CONTENT_TYPE) return null
        return try {
            ProtoBuf.decodeFromByteArray(serializer, response.body.bytes())
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        // Well under the server's request limit, at about 100 bytes a reference
        const val CLAIM_CHUNK = 500

        const val AUTHORIZATION = "Authorization"
        const val CONTENT_ENCODING = "Content-Encoding"
        const val RANGE = "Range"
        const val HTTP_OK = 200
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_LARGE = 413

        // The protocol version whose servers take files in parts
        const val PARTS_SINCE = 6

        // A proxy that takes no request this small would take few of an app's requests at all
        const val MIN_PART_BYTES = 256L * 1024

        // Below this, gzip's header and the work cost more than the bytes saved.
        const val COMPRESS_FROM = 1024
        val PROTOBUF = SyncHttp.CONTENT_TYPE.toMediaType()
    }
}
