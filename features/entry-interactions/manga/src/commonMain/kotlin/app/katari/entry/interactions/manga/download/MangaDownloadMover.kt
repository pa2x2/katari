package app.katari.entry.interactions.manga.download

import app.katari.entry.interactions.download.EntryChapterMove
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceManager

/** Moves chapter downloads, with their results, to where their chapters look for them now. */
internal class MangaDownloadMover(
    private val downloadManager: DownloadManager,
    private val provider: DownloadProvider,
    private val cache: DownloadCache,
    private val sourceManager: SourceManager,
) {
    /** See [app.katari.entry.interactions.download.EntryDownloadProcessor.moveDownloads]. */
    suspend fun move(from: Entry, to: Entry, moves: List<EntryChapterMove>) = withIOContext {
        val fromSource = sourceManager.getOrStub(from.source)
        val (fromDir, downloads) = provider.findChapterDirsById(moves.map { it.former }, from, fromSource)
            ?: return@withIOContext
        if (downloads.isEmpty()) return@withIOContext
        val toSource = sourceManager.getOrStub(to.source)
        val toDir = provider.getEntryDir(to.downloadFolderTitle, toSource).getOrThrow()
        val present = provider.findChapterDirsById(moves.map { it.current }, to, toSource)?.second.orEmpty()
        val folders = Folders(from = fromDir, to = toDir)

        val left = mutableSetOf<String>()
        val arrived = mutableSetOf<String>()
        try {
            moves.forEach { move ->
                val download = downloads[move.former.id] ?: return@forEach
                val formerDirName = checkNotNull(download.chapterDirName) { "Chapter download has no name" }
                when (val outcome = folders.move(download, present[move.current.id], move)) {
                    Outcome.InPlace -> Unit
                    Outcome.Removed -> left += formerDirName
                    is Outcome.Moved -> {
                        left += formerDirName
                        arrived += outcome.dirName
                    }
                    Outcome.Failed -> logcat(LogPriority.ERROR) { "Failed to move chapter download: ${download.name}" }
                }
            }
        } finally {
            withContext(NonCancellable) {
                if (left.isNotEmpty()) cache.removeChapterDirs(left, from)
                cache.addChapters(arrived, toDir, to)
            }
        }
        if (!folders.same && fromDir.listFiles()?.isEmpty() == true) {
            val _ = downloadManager.deleteManga(from, fromSource, removeQueued = false)
        }
    }

    private fun Folders.move(download: StorageFile, present: StorageFile?, move: EntryChapterMove): Outcome {
        val formerName = checkNotNull(download.name) { "Chapter download has no name" }
        val chapter = move.current
        val currentNames = provider.getValidChapterDirNames(chapter.name, chapter.scanlator, chapter.url)
        if (same && formerName in currentNames) return Outcome.InPlace
        // Results still being written are made again for the chapter's new name
        provider.getChapterUnfinishedResultNames(formerName).forEach { from.findFile(it)?.delete() }
        val formerResults = provider.getChapterResultNames(formerName).map(from::findFile)

        // Where the storage ignores case, a download whose name only changes its capitalization is found as both
        val isOther = present != null && !(same && present.name.equals(formerName, ignoreCase = true))
        if (isOther) {
            formerResults.forEach { it?.delete() }
            return if (download.delete()) Outcome.Removed else Outcome.Failed
        }

        val dirName = provider.getChapterDirName(chapter.name, chapter.scanlator, chapter.url)
        val name = if (download.isFile) "$dirName.cbz" else dirName
        if (place(download, name) == null) return Outcome.Failed
        formerResults.zip(provider.getChapterResultNames(name)).forEach { (result, newName) ->
            if (result != null) {
                val _ = place(result, newName)
            }
        }
        return Outcome.Moved(dirName)
    }

    /** The folders of the entry the downloads leave and of the one they go to. */
    private class Folders(val from: StorageFile, val to: StorageFile) {
        val same = from.uri == to.uri

        /** Gives [file] its new place under [name], or returns null where that failed. */
        fun place(file: StorageFile, name: String): StorageFile? =
            if (same) file.readyForRename(name)?.renameTo(name) else file.moveTo(to, name)
    }

    private sealed interface Outcome {
        data object InPlace : Outcome
        data object Removed : Outcome
        data class Moved(val dirName: String) : Outcome
        data object Failed : Outcome
    }
}
