package app.katari.sync.client.localsource.send

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.AccountServer
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.kind.localtitle.LocalFileKind
import app.katari.sync.client.localsource.file.LocalFileContents
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.UploadResult
import app.katari.sync.client.server.UploadSource
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.title.LocalTitleFile
import tachiyomi.source.local.title.LocalTitleFolders
import java.io.IOException
import app.katari.sync.data.Unsent as UnsentFile

/**
 * Puts the files of local titles on the server, once their records say they are coming ([LocalFileKind]). Whatever part
 * of a file the server has already, an upload goes on from there.
 */
@Inject
class LocalTitleUploads(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val server: AccountServer,
    private val rule: FileTransferRule,
    private val folders: Lazy<LocalTitleFolders>,
    private val contents: LocalFileContents,
    private val progress: LocalSendingProgress,
) {
    /** Makes sure the server has [file], whose bytes are [source]; false when it can't go there now. */
    suspend fun put(file: FileReference, source: UploadSource): Boolean {
        if (!rule.allowsLocalTitlesNow()) return false
        return try {
            val client = server.client()?.takeIf { it.takes(FileCategory.LOCAL_TITLE) } ?: return false
            client.claimFiles(listOf(file)).missing.isEmpty() || client.uploadFile(file, source) == UploadResult.STORED
        } catch (e: SyncFailure) {
            logcat(LogPriority.INFO, e) { "The cover of a local title waits for the server" }
            false
        }
    }

    /**
     * Sends the files of [title] the server lacks, calling [onSent] as records of them are ready to push. Those it
     * doesn't take are left, and told in [progress]. Returns the files it tried, or null when it stopped before it
     * tried each of them, the network being no longer one to send files on. A large title's files get their records a
     * batch at a time, so more can be waiting by the time these are sent.
     */
    suspend fun send(title: LocalTitleId, onSent: () -> Unit): Set<UnsentFile>? {
        // Tried again as with a server that can't be reached: a token that can't be read now can be a moment later
        val client = server.client() ?: throw SyncFailure.Unreachable(IOException("No token to call the server with"))
        // Tried again as well: whoever runs the server may update it any time
        if (!client.takes(FileCategory.LOCAL_TITLE)) throw SyncFailure.Unreachable(IOException("The server is too old"))
        val unsent = unsent(title)
        val here = title.entryType?.let { folders.value.readFolder(it, title.folder) }?.files.orEmpty()
            .associateBy { it.path }
        val withoutRoom = ArrayList<UnsentFile>()
        val tooLarge = ArrayList<UnsentFile>()
        val claim = client.claimFiles(unsent.map { it.reference }.distinct())
        val missing = claim.missing.toHashSet()
        var room = claim.storageLeft ?: Long.MAX_VALUE
        val (lacking, there) = unsent.partition { it.reference in missing }
        there.chunked(RECORDED_AT_ONCE).forEach {
            sent(title, it)
            onSent()
        }
        lacking.forEach { file ->
            if (!rule.allowsLocalTitlesNow()) return null
            val source = here[file.path] ?: return@forEach
            if (file.size > room) {
                withoutRoom += file
                return@forEach
            }
            when (upload(client, file, source)) {
                UploadResult.STORED -> {
                    sent(title, listOf(file))
                    room -= file.size
                    onSent()
                }
                UploadResult.CHANGED -> handler.await(inTransaction = true) {
                    sync_local_sourceQueries.readAgain(title.type, title.folder, file.path)
                    sync_local_sourceQueries.checkAt(title.type, title.folder, 0)
                }
                // Tried again with whatever else is left of the title
                UploadResult.UNREADABLE -> Unit
                UploadResult.TOO_LARGE -> tooLarge += file
                UploadResult.STORAGE_FULL -> withoutRoom += file
            }
        }
        val held = RefusedFiles(
            withoutRoom = withoutRoom.size,
            smallestWithoutRoom = withoutRoom.minOfOrNull { it.size },
            tooLarge = tooLarge.size,
            bytes = (withoutRoom + tooLarge).sumOf { it.size },
        )
        progress.hold(title, held.takeIf { it.bytes > 0 })
        return unsent.toSet()
    }

    /** The files of [title] here that no device has finished sending. */
    suspend fun unsent(title: LocalTitleId): List<UnsentFile> =
        handler.awaitList { sync_local_sourceQueries.unsent(title.type, title.folder) }

    /** The titles left with a file the server had no room for and has now. Asks once, however many titles wait. */
    suspend fun fittingNow(): Set<LocalTitleId> {
        if (!progress.lacksRoom()) return emptySet()
        val claim = server.client()?.claimFiles(emptyList()) ?: return emptySet()
        return progress.fitting(room = claim.storageLeft ?: Long.MAX_VALUE)
    }

    private suspend fun upload(client: SyncServerClient, file: UnsentFile, source: LocalTitleFile): UploadResult = try {
        contents.read(source) { client.uploadFile(file.reference, it, progress::sending) }
    } catch (e: IOException) {
        logcat(LogPriority.WARN, e) { "Can't read a chapter of a local title to send it" }
        UploadResult.UNREADABLE
    } finally {
        progress.sending(0)
    }

    /** Records that the server has [files], unless they were changed since. */
    private suspend fun sent(title: LocalTitleId, files: List<UnsentFile>) {
        writing.write { session ->
            files.forEach { file ->
                val stored = sync_recordsQueries.getByKey(file.record_key).awaitAsOneOrNull() ?: return@forEach
                if (stored.deleted) return@forEach
                val payload = LocalFileKind.decode(stored.payload)
                val content = payload.content.value
                when {
                    content.file.sha256 != file.sha256 -> Unit
                    // Offered again to a server that may have lost it
                    content.sender == null -> sync_local_sourceQueries.markSent(file.record_key)
                    else -> session.change(
                        LocalFileKind,
                        file.record_key,
                        payload.copy(content = Stamped(content.copy(sender = null), session.newEdit())),
                    )
                }
            }
        }
        progress.sent(files.sumOf { it.size })
    }

    private val UnsentFile.reference get() = FileReference(FileCategory.LOCAL_TITLE, sha256, size)

    private companion object {
        // Few enough that nothing else waits long for the database
        const val RECORDED_AT_ONCE = 500
    }
}
