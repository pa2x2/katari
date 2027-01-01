package app.katari.sync.client.localsource.check

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.localtitle.LocalFileKind
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.client.merge.RecordState
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.title.LocalTitleFolders
import app.katari.sync.data.Sync_local_source_copies as Copy

/** Records what the files of a title on this device are where the account doesn't have them so. */
@Inject
class LocalFileRecords(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val folders: Lazy<LocalTitleFolders>,
    private val titles: LocalLibraryTitles,
) {
    /**
     * Records those of [here] that are new or changed on [device], [chapters] being the paths of the title's chapters.
     * A record for one of [missing], the files that were here and aren't any more, goes only where one of [here] is the
     * same file under another name. Returns whether anything was recorded.
     */
    internal suspend fun record(
        title: LocalTitleId,
        type: EntryType,
        device: DeviceId,
        here: List<FileHere>,
        chapters: Set<String>,
        missing: List<Copy>,
    ): Boolean {
        val going = handler.await { here.filter { editTime(title, it, now = { NOT_RECORDED }) != null } }
        if (going.isEmpty()) return false
        // Read before the write, which every other write waits for
        val contents = going.associate { it.path to contentOf(type, it, isChapter = it.path in chapters, device) }
        return writing.write { session ->
            if (!titles.isStillSent(this, title)) return@write false
            val recorded = going.filter { file ->
                val at = editTime(title, file, session::newEdit) ?: return@filter false
                val payload = LocalFilePayload(
                    title.type,
                    title.folder,
                    file.path,
                    Stamped(contents.getValue(file.path), at),
                )
                session.change(LocalFileKind, LocalTitleRecords.fileKey(title, file.path), payload)
                true
            }
            deleteReplaced(session, title, here, recorded, missing)
            recorded.isNotEmpty()
        }
    }

    /** What a record of [file] made now is stamped with; null where none is to be made. */
    private suspend fun Database.editTime(
        title: LocalTitleId,
        file: FileHere,
        now: suspend () -> HybridTimestamp,
    ): HybridTimestamp? {
        val stored = sync_recordsQueries.getByKey(LocalTitleRecords.fileKey(title, file.path)).awaitAsOneOrNull()
        val content = stored?.let { LocalFileKind.lastContent(RecordState.of(it.deleted, it.payload)) }
        val there = when {
            stored == null || content == null -> null
            stored.deleted -> FileThere.Deleted(content.value.file.sha256)
            else -> FileThere.Kept(content.value.file.sha256, isOwnChange = stored.change_id != null)
        }
        return when (file.differenceFrom(there)) {
            // Gives way to a file another device added there first
            FileDifference.NEW_HERE -> Stamped.UNKNOWN_EDIT
            FileDifference.CHANGED_HERE -> if (stored?.synced == true) now() else checkNotNull(content).at
            FileDifference.NEW_AFTER_DELETION -> now()
            FileDifference.NONE, FileDifference.CHANGED_ELSEWHERE, FileDifference.DELETED_ELSEWHERE,
            FileDifference.SEPARATE,
            -> null
        }
    }

    private suspend fun contentOf(
        type: EntryType,
        file: FileHere,
        isChapter: Boolean,
        device: DeviceId,
    ) = LocalFileContent(
        file = file.content,
        modifiedAt = file.file.modifiedAt,
        isPictureFolder = file.file.isPictureFolder,
        inside = if (isChapter) insideOf(type, file) else null,
        text = if (file.path == LocalTitleDetailsFile.NAME && file.content.size <= LocalFileContent.MAX_TEXT_BYTES) {
            withContext(Dispatchers.IO) { file.file.file.openInputStream().use { it.readBytes() }.decodeToString() }
        } else {
            null
        },
        sender = device,
    )

    private suspend fun insideOf(type: EntryType, file: FileHere): String? = try {
        folders.value.readChapterInside(type, file.file.file)?.toJson()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // It is sent as it is; opening it says what is wrong
        logcat(LogPriority.WARN, e) { "Can't read what a chapter says about itself" }
        null
    }

    private suspend fun Database.deleteReplaced(
        session: ApplySession,
        title: LocalTitleId,
        here: List<FileHere>,
        recorded: List<FileHere>,
        missing: List<Copy>,
    ) {
        val newContents = recorded.mapTo(HashSet()) { it.content.sha256 }
        missing.filter { it.agreed_sha256 == it.sha256 }
            .filter { gone -> gone.sha256 in newContents || here.any { it.isOtherFormOf(gone) } }
            .forEach { gone ->
                val key = LocalTitleRecords.fileKey(title, gone.path)
                val stored = sync_recordsQueries.getByKey(key).awaitAsOneOrNull() ?: return@forEach
                val content = LocalFileKind.lastContent(RecordState.of(stored.deleted, stored.payload))
                if (content?.value?.file?.sha256 == gone.sha256) session.delete(LocalFileKind, key)
            }
    }

    /** Whether a folder of pictures went as one file before and goes picture by picture now, or the other way round. */
    private fun FileHere.isOtherFormOf(gone: Copy): Boolean =
        (gone.is_picture_folder && path.startsWith("${gone.path}/")) ||
            (file.isPictureFolder && gone.path.startsWith("$path/"))

    private companion object {
        /** Stands for any time where only whether there is one matters. */
        val NOT_RECORDED = Stamped.UNKNOWN_EDIT
    }
}
