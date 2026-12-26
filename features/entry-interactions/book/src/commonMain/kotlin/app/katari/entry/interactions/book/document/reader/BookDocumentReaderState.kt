package app.katari.entry.interactions.book.document.reader

import app.katari.entry.interactions.book.navigation.BookChapterReadingOrder
import app.katari.entry.interactions.book.preparation.BookOpeningProgress
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.reader.navigation.EntryReaderNavigationPresentation
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadRequest
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceFix

internal data class BookDocumentReaderState(
    val entryTitle: String,
    /** Whether the title is always one chapter, which then goes unnamed. */
    val singleTitle: Boolean = false,
    val readingOrder: BookChapterReadingOrder,
    val navigationPresentation: EntryReaderNavigationPresentation = EntryReaderNavigationPresentation(
        chapters = readingOrder.chapters,
        progressLabels = emptyMap(),
    ),
    val currentChapterId: Long,
    val window: EntryChildWindow<EntryChapter>,
    /** Kept here rather than read from [readingOrder], whose chapters don't change while the reader is open. */
    val bookmarkedChapterIds: Set<Long> = emptySet(),
    /** Titles of the groups the chapters belong to, which transitions into another group name. */
    val chapterGroupTitles: Map<ChapterGroupId, ChapterGroupTitle> = emptyMap(),
    val entryCompleted: Boolean,
    val loadedSections: Map<Long, BookDocumentPublicationSections<EntryChapter>>,
    val publicationNavigation: Map<Long, List<BookNavigationItem>> = emptyMap(),
    val navigationLocator: BookLocator? = null,
    val loadStates: Map<Long, BookDocumentChapterLoadState> = emptyMap(),
    /** A chapter the reader asked to open that is still loading or failed to; null once it opens. */
    val chapterSelection: BookDocumentChapterSelectionLoad? = null,
    val chromeVisible: Boolean = false,
    val navigationVisible: Boolean = false,
    val settingsVisible: Boolean = false,
    val childWebView: EntryChildWebViewResolution.Available? = null,
    val navigationRequest: BookDocumentNavigationRequest? = null,
    val auxiliarySection: BookDocumentSection<EntryChapter>? = null,
) {
    val hasOneChapter: Boolean
        get() = readingOrder.chapters.size == 1
}

internal sealed interface BookDocumentChapterLoadState {
    data object Loading : BookDocumentChapterLoadState

    /** [fix] is what the chapter's source needs of the person before it gives the chapter. */
    data class Failed(
        val message: String,
        val fix: SourceFix? = null,
        val missingSource: ViewedMissingSource? = null,
        /** The download the chapter waits for, which the person hasn't agreed to yet. */
        val neededDownload: ChapterDownloadRequest? = null,
    ) : BookDocumentChapterLoadState
}

internal data class BookDocumentChapterSelectionLoad(
    val chapter: EntryChapter,
    val loadState: BookDocumentChapterLoadState,
    /** The step a loading chapter's opening is on; null until it reports one. */
    val progress: BookOpeningProgress? = null,
)
