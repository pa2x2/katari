package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.paging.BookDocumentPage
import app.katari.entry.interactions.book.reader.BookReaderProgress
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.viewer.EntryChildWindow
import tachiyomi.domain.entry.model.EntryChapter

/** Binds reader settings to the mode-independent viewport. */
@Composable
internal fun BookDocumentReaderViewport(
    currentChapter: EntryChapter,
    currentChapterId: Long,
    window: EntryChildWindow<EntryChapter>,
    loadedSections: Map<Long, BookDocumentPublicationSections<EntryChapter>>,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    navigationRequest: BookDocumentNavigationRequest?,
    textSizePercent: Int,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onAnchorMissing: (String) -> Unit,
    onInternalLinkClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onScrollStarted: () -> Unit,
    onUserScrollStarted: () -> Unit,
    onReadOn: () -> Unit,
    onReaderTap: () -> Unit,
    settings: app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderSettingBindings,
    chromeVisible: Boolean,
    keys: BookDocumentReaderKeys,
    eInkRefresh: EInkRefreshState,
    /** What each page shows at its foot, which turns with it, given its numbers: those of its section's pages. */
    pageFooter: @Composable (BookReaderProgress.Page?) -> Unit,
    /** False while [pageFooter] only keeps clear of the navigation bar. */
    pageFooterShows: Boolean,
    modifier: Modifier = Modifier,
    onSeekPages: (List<BookDocumentPage>) -> Unit = {},
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit = {},
) {
    val mode by settings.readingMode.state.collectAsState()
    val pageLayout by settings.pageLayout.state.collectAsState()
    val tapZones by settings.tapZones.state.collectAsState()
    val inversion by settings.tapInversion.state.collectAsState()
    val pageTurn by settings.pageTurn.state.collectAsState()
    val volume by settings.volumeKeys.state.collectAsState()
    val invertVolume by settings.invertVolumeKeys.state.collectAsState()
    BookDocumentModeViewport(
        currentChapter, currentChapterId, window, loadedSections, loadStates, navigationRequest, textSizePercent,
        onLocation, onChapterBoundaryReached, onTransitionRetry, onChapterEndObservation, onAnchorMissing,
        onInternalLinkClick,
        onExternalLinkClick, onScrollStarted, onUserScrollStarted, onReadOn, onReaderTap,
        mode.effectiveValue, pageLayout.effectiveValue, tapZones.effectiveValue, inversion.effectiveValue,
        pageTurn.effectiveValue,
        volume.effectiveValue, invertVolume.effectiveValue, chromeVisible, keys, eInkRefresh, pageFooter,
        pageFooterShows, modifier, onSeekPages, onViewportLocation,
    )
}
