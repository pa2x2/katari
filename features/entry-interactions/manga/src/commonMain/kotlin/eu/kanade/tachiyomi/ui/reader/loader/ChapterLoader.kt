package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.openEpub
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.manga.download.DownloadManager
import app.katari.entry.interactions.manga.download.DownloadProvider
import app.katari.entry.interactions.manga.page.MangaPageStore
import app.katari.entry.interactions.manga.page.acquisition.MangaPageAcquisitionCoordinator
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadConsent
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadNeededException
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSources
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.source.entry.EntryImageSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.toEntryChapter
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.joinedScanlators
import tachiyomi.domain.source.model.UnifiedStubSource
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.isLocal
import tachiyomi.source.local.server.ServerFileException

/**
 * Loader used to retrieve the [PageLoader] for a given chapter.
 */
internal class ChapterLoader(
    private val context: PlatformContext,
    private val archives: ArchiveOpener,
    private val downloadManager: DownloadManager,
    private val downloadProvider: DownloadProvider,
    private val manga: Entry,
    private val sourceManager: SourceManager,
    private val missingSources: ViewedMissingSources,
    private val errorMessages: SourceErrorMessages,
    private val pageStore: MangaPageStore,
    private val pageAcquisition: MangaPageAcquisitionCoordinator,
    private val appScope: CoroutineScope,
    /** Null where a chapter that isn't on this device stays away, as for a preview of its pages. */
    private val arrivals: ChapterArrivals?,
) {

    /**
     * Assigns the chapter's page loader and loads the its pages. Returns immediately if the chapter
     * is already loaded. [consent] decides whether a chapter that has to be downloaded first may be where that costs
     * the person. [onStep] hears what the load waits on, from the IO thread.
     */
    suspend fun loadChapter(
        chapter: ReaderChapter,
        consent: ChapterDownloadConsent,
        onStep: (ReaderStartupStep) -> Unit = {},
    ) {
        if (chapterIsReady(chapter)) {
            return
        }

        if (chapter.state is ReaderChapter.State.Error) {
            chapter.pageLoader?.recycle()
            chapter.pageLoader = null
        }
        chapter.state = ReaderChapter.State.Loading
        withIOContext {
            logcat { "Loading pages for ${chapter.chapter.name}" }
            var pageLoader: PageLoader? = null
            try {
                val resolvedLoader = getPageLoader(chapter, consent, onStep)
                pageLoader = resolvedLoader
                chapter.pageLoader = resolvedLoader

                val pages = resolvedLoader.getPages()
                    .onEach { it.chapter = chapter }

                if (pages.isEmpty()) {
                    throw ReaderLoadException(
                        message = context.stringResource(emptyMessage(chapter, resolvedLoader)),
                        canRetry = !resolvedLoader.isLocal,
                    )
                }

                chapter.state = ReaderChapter.State.Loaded(pages)
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    chapter.state = ReaderChapter.State.Error(e)
                    throw e
                }
                val failure = when {
                    e is ReaderLoadException -> e
                    e is ChapterDownloadNeededException -> ReaderLoadException(
                        message = context.stringResource(e.explanation),
                        canRetry = true,
                        cause = e,
                        neededDownload = e.request,
                    )
                    e is ServerFileException -> ReaderLoadException(
                        message = context.stringResource(e.problem.message),
                        canRetry = true,
                        cause = e,
                    )
                    pageLoader?.isLocal == true -> ReaderLoadException(
                        message = e.message ?: "The local chapter content could not be read.",
                        canRetry = false,
                        cause = e,
                    )
                    else -> sourceFailure(e, (chapter.manga ?: manga).source)
                }
                chapter.state = ReaderChapter.State.Error(failure)
                throw failure
            }
        }
    }

    private fun sourceFailure(error: Throwable, sourceId: Long) = ReaderLoadException(
        message = errorMessages.message(context, error, sourceId),
        canRetry = true,
        cause = error,
        fix = errorMessages.fix(error, sourceId),
    )

    /** What a chapter without pages tells: a local file, which the person can look into, says that it has no pictures. */
    private fun emptyMessage(chapter: ReaderChapter, loader: PageLoader): StringResource = when {
        !(chapter.manga ?: manga).isLocal() -> MR.strings.page_list_empty_error
        loader is DirectoryPageLoader -> MR.strings.local_folder_without_pictures
        else -> MR.strings.local_file_without_pictures
    }

    /**
     * Checks [chapter] to be loaded based on present pages and loader in addition to state.
     */
    private fun chapterIsReady(chapter: ReaderChapter): Boolean {
        return chapter.state is ReaderChapter.State.Loaded && chapter.pageLoader != null
    }

    /**
     * Returns the page loader to use for this [chapter].
     */
    private suspend fun getPageLoader(
        chapter: ReaderChapter,
        consent: ChapterDownloadConsent,
        onStep: (ReaderStartupStep) -> Unit,
    ): PageLoader {
        val dbChapter = chapter.chapter
        val chapterManga = chapter.manga ?: manga
        val chapterUnifiedSource = sourceManager.getOrStub(chapterManga.source)
        val localSource = chapterUnifiedSource as? LocalSource
        if (localSource != null) {
            dbChapter.toDomainChapter()?.toEntryChapter()?.let { file ->
                arrivals?.await(chapterManga, file, consent) { onStep(ReaderStartupStep.Downloading(it)) }
            }
        }
        val isDownloaded = downloadManager.isChapterDownloaded(
            dbChapter.name,
            dbChapter.scanlators.joinedScanlators(),
            dbChapter.url,
            chapterManga.downloadFolderTitle,
            chapterManga.source,
            skipCache = true,
        )
        if (isDownloaded || localSource != null) onStep(ReaderStartupStep.OpeningFile)
        return when {
            isDownloaded -> DownloadPageLoader(
                archives,
                chapter,
                chapterManga,
                chapterUnifiedSource,
                downloadProvider,
                pageStore,
            )
            localSource != null -> {
                try {
                    localSource.getFormat(chapter.chapter.url).let { format ->
                        when (format) {
                            is Format.Directory -> DirectoryPageLoader(format.file)
                            is Format.Archive -> ArchivePageLoader(archives.open(format.file), format.file, pageStore)
                            is Format.Epub -> EpubPageLoader(archives.openEpub(format.file))
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    throw ReaderLoadException(
                        message = error.message ?: "The local chapter content could not be read.",
                        canRetry = false,
                        cause = error,
                    )
                }
            }
            chapterUnifiedSource is EntryImageSource -> EntryPageLoader(
                chapter,
                chapterUnifiedSource,
                pageStore,
                pageAcquisition,
                appScope,
                onRequestPageList = { onStep(ReaderStartupStep.AskingSource(chapterUnifiedSource.name)) },
                describeFailure = { sourceFailure(it, chapterManga.source) },
            )
            chapterUnifiedSource is UnifiedStubSource -> {
                val missing = missingSources.of(chapterManga)
                throw ReaderLoadException(
                    message = missing?.message(context)
                        ?: context.stringResource(MR.strings.source_not_installed, chapterUnifiedSource.name),
                    canRetry = true,
                    missingSource = missing,
                )
            }
            else -> throw ReaderLoadException(
                message = context.stringResource(MR.strings.loader_not_implemented_error),
                canRetry = false,
            )
        }
    }
}
