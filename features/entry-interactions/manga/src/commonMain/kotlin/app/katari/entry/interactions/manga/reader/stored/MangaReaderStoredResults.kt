package app.katari.entry.interactions.manga.reader.stored

import app.katari.entry.interactions.manga.download.DownloadManager
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.toEntryChapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager

/**
 * Results kept beside the downloads of the chapters a reader opens, such as stored translations, read once per
 * chapter with [read] and again after the store's [changes], as work in the background finishes them while the reader
 * is open. Follows [changes] for as long as [scope] runs.
 */
internal class MangaReaderStoredResults<T : Any>(
    private val downloadManager: DownloadManager,
    private val sourceManager: SourceManager,
    private val series: () -> Entry?,
    private val read: suspend (EntryChapter, Entry, UnifiedSource) -> T?,
    changes: Flow<Unit>,
    scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val results = mutableMapOf<Long, T?>()

    init {
        scope.launch { changes.collect { mutex.withLock { results.clear() } } }
    }

    /** The result kept for [chapter], or `null` when it is not downloaded or has none. */
    suspend fun of(chapter: ReaderChapter): T? {
        val id = chapter.chapter.id ?: return null
        return mutex.withLock {
            if (id in results) return@withLock results[id]
            load(chapter).also { results[id] = it }
        }
    }

    /** Deletes the result kept for [chapter] with [delete] and keeps its download. */
    suspend fun delete(chapter: ReaderChapter, delete: suspend (EntryChapter, Entry, UnifiedSource) -> Unit) {
        val id = chapter.chapter.id ?: return
        mutex.withLock {
            located(chapter)?.let { (entryChapter, entry, source) -> delete(entryChapter, entry, source) }
            results[id] = null
        }
    }

    private suspend fun load(chapter: ReaderChapter): T? {
        val (entryChapter, entry, source) = located(chapter) ?: return null
        val downloaded = downloadManager.isChapterDownloaded(
            entryChapter.name,
            entryChapter.scanlator,
            entryChapter.url,
            entry.downloadFolderTitle,
            entry.source,
        )
        return if (downloaded) read(entryChapter, entry, source) else null
    }

    private fun located(chapter: ReaderChapter): Located? {
        val entryChapter = chapter.chapter.toDomainChapter()?.toEntryChapter() ?: return null
        val entry = chapter.manga ?: series() ?: return null
        val source = sourceManager.get(entry.source) ?: return null
        return Located(entryChapter, entry, source)
    }

    private data class Located(val chapter: EntryChapter, val entry: Entry, val source: UnifiedSource)
}
