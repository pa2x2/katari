package eu.kanade.tachiyomi.ui.reader.navigation

import app.katari.entry.interactions.manga.download.DownloadManager
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.source.local.isLocal

/** Tells the chapters the reader opens from this device, downloaded or the person's own, from those it has to fetch. */
internal class ReaderChapterFiles(private val downloads: DownloadManager, private val arrivals: ChapterArrivals) {
    /** [skipCache] looks at the files again rather than trusting what was seen of the downloads folder last. */
    fun isHere(owner: Entry, chapter: EntryChapter, skipCache: Boolean = false): Boolean = if (owner.isLocal()) {
        arrivals.isHere(owner, chapter.url)
    } else {
        downloads.isChapterDownloaded(
            chapterName = chapter.name,
            chapterScanlator = chapter.scanlator,
            chapterUrl = chapter.url,
            mangaTitle = owner.downloadFolderTitle,
            sourceId = owner.source,
            skipCache = skipCache,
        )
    }
}
