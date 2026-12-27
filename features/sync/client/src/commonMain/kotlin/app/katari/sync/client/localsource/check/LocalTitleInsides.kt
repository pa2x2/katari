package app.katari.sync.client.localsource.check

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.localtitle.chapter.ChapterFinder
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.file.TitleFilePath
import app.katari.localtitle.file.TitleFileTree
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.file.local.contentOf
import app.katari.sync.client.kind.localtitle.LocalTitleKind
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.client.localsource.send.LocalTitleUploads
import app.katari.sync.client.server.asUploadSource
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitlePayload
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.title.LocalTitleFolder
import tachiyomi.source.local.title.LocalTitleFolders
import tachiyomi.source.local.title.LocalTitleInside
import app.katari.sync.data.Sync_local_source_files as FileRow

/**
 * Records that the account keeps a title, with what its files say about it inside and the cover taken out of its first
 * chapter. Devices can each have some of a title's chapters, so only the one that has the first changes these.
 */
@Inject
class LocalTitleInsides(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val folders: Lazy<LocalTitleFolders>,
    private val uploads: LocalTitleUploads,
    private val titles: LocalLibraryTitles,
) {
    /** What the account has of the title; null while it doesn't keep it. */
    suspend fun recorded(title: LocalTitleId): LocalTitlePayload? =
        handler.await { sync_recordsQueries.getByKey(LocalTitleRecords.titleKey(title)).awaitAsOneOrNull() }
            ?.takeUnless { it.deleted }
            ?.let { LocalTitleKind.decode(it.payload) }

    /**
     * Records the title as its [folder] here has it. Returns false when its cover couldn't go to the server now, which
     * leaves the record without one: other devices would only find that the server doesn't have it.
     */
    suspend fun record(title: LocalTitleId, type: EntryType, folder: LocalTitleFolder): Boolean {
        val before = recorded(title)
        val there = handler.awaitList { sync_local_sourceQueries.files(title.type, title.folder) }
        if (before != null && !hasFirstChapter(type, folder, there)) return true
        val inside = read(type, title.folder)
        val cover = inside?.cover?.let { it to withContext(Dispatchers.IO) { contentOf(it) } }
        val coverIsThere = cover == null || cover.second == before?.cover?.value ||
            uploads.put(cover.second.reference(FileCategory.LOCAL_TITLE), cover.first.asUploadSource())
        writing.write { session ->
            if (!titles.isStillSent(this, title)) return@write
            val key = LocalTitleRecords.titleKey(title)
            val stored = sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
            val last = stored?.takeUnless { it.deleted }?.let { LocalTitleKind.decode(it.payload) }
            suspend fun <T> field(value: T, last: Stamped<T>?): Stamped<T> = when {
                last?.value == value && last != null -> last
                stored == null -> Stamped(value, Stamped.UNKNOWN_EDIT)
                else -> Stamped(value, session.newEdit())
            }
            val payload = LocalTitlePayload(
                type = title.type,
                folder = title.folder,
                cover = field(cover?.second.takeIf { coverIsThere }, last?.cover),
                inside = field(inside?.details?.let(LocalTitleDetailsFile::write), last?.inside),
            )
            session.change(LocalTitleKind, key, payload)
        }
        return coverIsThere
    }

    /** Whether the first chapter of the title, put together from the files here and [there], is a file here. */
    private fun hasFirstChapter(type: EntryType, folder: LocalTitleFolder, there: List<FileRow>): Boolean {
        val here = folder.files.map { TitleFilePath(it.path, it.isPictureFolder) }
        val pathsHere = here.mapTo(HashSet()) { it.path }
        val notHere = there.filter { it.path !in pathsHere }.map { TitleFilePath(it.path, it.is_picture_folder) }
        val whole = TitleFileTree.of(here + notHere)
        // The seasons' names don't change which chapter is the first
        val chapters = ChapterFinder(type) { it }.chapterPaths(whole, folder.details ?: detailsIn(there))
        return chapters.firstOrNull { whole.find(it) != null } in pathsHere
    }

    private fun detailsIn(files: List<FileRow>): LocalTitleDetails? {
        val text = files.find { it.path == LocalTitleDetailsFile.NAME }?.text ?: return null
        return try {
            LocalTitleDetailsFile.readSent(text)
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Can't read the details another device sent" }
            null
        }
    }

    private suspend fun read(type: EntryType, folder: String): LocalTitleInside? = try {
        folders.value.readTitleInside(type, folder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Can't read what a title's files say about it" }
        null
    }
}
