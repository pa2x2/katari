package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.core.archive.ArchiveOpener
import app.katari.entry.interactions.manga.download.DownloadProvider
import app.katari.entry.interactions.manga.page.MangaPageStore
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.joinedScanlators

/**
 * Loader used to load a chapter from the downloaded chapters, which are read as the archive or the folder they were
 * saved as.
 */
internal class DownloadPageLoader(
    private val archives: ArchiveOpener,
    private val chapter: ReaderChapter,
    private val manga: Entry,
    private val source: UnifiedSource,
    private val downloadProvider: DownloadProvider,
    private val pageStore: MangaPageStore,
) : PageLoader() {

    private var savedPageLoader: PageLoader? = null

    override var isLocal: Boolean = true

    override suspend fun getPages(): List<ReaderPage> {
        val dbChapter = chapter.chapter
        val chapterPath = downloadProvider.findChapterDir(
            dbChapter.name,
            dbChapter.scanlators.joinedScanlators(),
            dbChapter.url,
            manga.downloadFolderTitle,
            source,
        ) ?: return emptyList()
        val loader = if (chapterPath.isFile) {
            ArchivePageLoader(archives.open(chapterPath), chapterPath, pageStore)
        } else {
            DirectoryPageLoader(chapterPath)
        }
        savedPageLoader = loader
        return loader.getPages()
    }

    override fun recycle() {
        super.recycle()
        savedPageLoader?.recycle()
    }

    override suspend fun loadPage(page: ReaderPage) {
        savedPageLoader?.loadPage(page)
    }

    override suspend fun musicUri(page: ReaderPage): String? = savedPageLoader?.musicUri(page)
}
