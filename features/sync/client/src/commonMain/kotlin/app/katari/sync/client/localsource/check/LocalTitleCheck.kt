package app.katari.sync.client.localsource.check

import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.file.LocalFileContents
import app.katari.sync.client.payload.SyncedFile
import app.katari.sync.protocol.device.DeviceId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.title.LocalTitleFile
import tachiyomi.source.local.title.LocalTitleFolder
import tachiyomi.source.local.title.LocalTitleFolders
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import app.katari.sync.data.Sync_local_source_copies as Copy

/**
 * Compares the folder of a title on this device with what the account has of it, and records what is new or changed
 * here ([LocalFileRecords]), for the files to be sent afterwards. A folder or a file that isn't here changes nothing:
 * it may be on a card that was taken out.
 */
@Inject
class LocalTitleCheck(
    private val handler: DatabaseHandler,
    private val folders: Lazy<LocalTitleFolders>,
    private val contents: LocalFileContents,
    private val records: LocalFileRecords,
    private val insides: LocalTitleInsides,
) {
    /**
     * Checks [title], calling [onRecorded] each time there is something for a sync run to push. Returns how long until
     * its folder is worth looking at again without a reason to.
     */
    suspend fun check(title: LocalTitleId, device: DeviceId, onRecorded: () -> Unit): Duration {
        val type = title.entryType ?: return REGULARLY
        val folder = readFolder(title) ?: return LATER
        var next = REGULARLY
        fun again(wait: Duration) {
            next = minOf(next, wait)
        }
        val before = insides.recorded(title)
        // First, so other devices show the title while its files are still being read here
        if (before == null) {
            if (!insides.record(title, type, folder)) again(COVER_WAITS)
            onRecorded()
        }
        handler.await { sync_local_sourceQueries.agreeOnCopies() }
        val known = handler.awaitList { sync_local_sourceQueries.copies(title.type, title.folder) }
            .associateBy { it.path }
        val listed = folder.files.filter { it.size > 0 }
        val paths = listed.mapTo(HashSet()) { it.path }
        val missing = known.values.filter { it.path !in paths }
        var changed = false
        listed.inBatches().forEach { batch ->
            val here = batch.mapNotNull { file ->
                val copy = known[file.path]
                val content = when {
                    copy != null && copy.describes(file) -> SyncedFile(copy.sha256, copy.size)
                    file.isBeingWritten() -> null.also { again(SOON) }
                    else -> read(title, file).also { if (it == null) again(LATER) }
                }
                content?.let { FileHere(file, it, copy?.agreed_sha256) }
            }
            if (records.record(title, type, device, here, folder.chapters, missing)) {
                changed = true
                onRecorded()
            }
        }
        if (missing.isNotEmpty()) {
            handler.await(inTransaction = true) {
                missing.forEach { sync_local_sourceQueries.forgetCopy(title.type, title.folder, it.path) }
            }
        }
        if (before != null && (changed || before.cover.value == null)) {
            if (!insides.record(title, type, folder)) again(COVER_WAITS)
            onRecorded()
        }
        return next
    }

    private suspend fun readFolder(title: LocalTitleId): LocalTitleFolder? = try {
        title.entryType?.let { folders.value.readFolder(it, title.folder) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Such as a mistake in its details.json, which the title's own page tells
        logcat(LogPriority.WARN, e) { "Can't read the folder of a local title" }
        null
    }

    private fun LocalTitleFile.isBeingWritten(): Boolean =
        Clock.System.now().toEpochMilliseconds().milliseconds - modifiedAt.milliseconds in Duration.ZERO..<SETTLES

    /** Names [file] by its content and keeps that; null when it can't be read, or changed meanwhile. */
    private suspend fun read(title: LocalTitleId, file: LocalTitleFile): SyncedFile? {
        val content = try {
            contents.contentOf(file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Can't read a file of a local title" }
            null
        } ?: return null
        handler.await {
            sync_local_sourceQueries.putCopy(
                type = title.type,
                folder = title.folder,
                path = file.path,
                isPictureFolder = file.isPictureFolder,
                diskSize = file.size,
                modifiedAt = file.modifiedAt,
                sha256 = content.sha256,
                size = content.size,
            )
        }
        return content
    }

    private fun Copy.describes(file: LocalTitleFile): Boolean =
        disk_size == file.size && modified_at == file.modifiedAt && is_picture_folder == file.isPictureFolder

    /** So a title with many files, or large ones, is there for other devices before all of it was read here. */
    private fun List<LocalTitleFile>.inBatches(): List<List<LocalTitleFile>> {
        val batches = mutableListOf(ArrayList<LocalTitleFile>())
        var bytes = 0L
        forEach { file ->
            if (batches.last().size == BATCH_FILES || bytes >= BATCH_BYTES) {
                batches += ArrayList<LocalTitleFile>()
                bytes = 0
            }
            batches.last() += file
            bytes += file.size
        }
        return batches
    }

    companion object {
        /** A refresh of the title looks at once, so this only finds what was added without one. */
        val REGULARLY = 6.hours
        val LATER = 1.hours
        private val SOON = 1.minutes
        private val COVER_WAITS = 15.minutes

        /** How long a file has to stay as it is before it counts as written to its end. */
        private val SETTLES = 30.seconds
        private const val BATCH_FILES = 100
        private const val BATCH_BYTES = 1L shl 30
    }
}
