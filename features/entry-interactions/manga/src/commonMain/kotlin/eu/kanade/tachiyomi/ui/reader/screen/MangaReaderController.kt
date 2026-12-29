package eu.kanade.tachiyomi.ui.reader.screen

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.katari.entry.interactions.manga.reader.text.interaction.MangaReaderTextInteraction
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.ShownEntryChildTransitions
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadConsent
import app.katari.entry.ui.source.SourceFixer
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.tts.ui.playback.ShortFormSpeechFailure
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.navigation.ChapterOpenException
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderViewer
import eu.kanade.tachiyomi.ui.reader.viewer.key.ReaderKeyCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*

/**
 * The reading session beside the view model, for as long as the reader's window is open: the viewer showing the pages,
 * auto scroll, moving between pages and chapters from the controls, the chapter's web page, the e-ink refreshes, and
 * the text features' link to the pages on screen.
 *
 * Each platform's host makes one in its window's [scope], gives it the viewer for the reading mode through
 * [setViewer], forwards the viewer's and the window's events to it, and shows [notices].
 */
@Stable
internal class MangaReaderController(
    val viewModel: ReaderViewModel,
    private val scope: CoroutineScope,
    val eInkRefresh: EInkRefreshState,
    /** The window position of the layer that hosts the translation popup. */
    overlayOrigin: () -> Pair<Float, Float>,
    /** Called once the viewer has been given its chapters, such as to take down a loading indicator. */
    private val onChaptersSet: () -> Unit = {},
) {
    private val mutableViewer = MutableStateFlow<ReaderViewer?>(null)
    val viewer: StateFlow<ReaderViewer?> = mutableViewer.asStateFlow()

    private val noticeChannel = Channel<MangaReaderNotice>(Channel.BUFFERED)

    /** Short messages about what just happened, which the screen shows. */
    val notices: Flow<MangaReaderNotice> = noticeChannel.receiveAsFlow()

    var isAutoScrollRunning by mutableStateOf(false)
        private set

    private var autoScrollSpeed = MangaReaderSettings.AUTO_SCROLL_LEVEL_DEFAULT

    /** The current chapter's web page, once its source has resolved it. */
    var chapterWebView by mutableStateOf<EntryChildWebViewResolution.Available?>(null)
        private set

    /** The chapter transitions seen so far, over every viewer the session goes through. */
    val shownTransitions = ShownEntryChildTransitions<ReaderChapter> { it.chapter.id }

    private var checkpointJob: Job? = null

    val textInteraction = MangaReaderTextInteraction(
        session = viewModel.textSession,
        translation = viewModel.textTranslation,
        visibleSurfaces = { viewer.value?.visibleTextSurfaces().orEmpty() },
        preloadedSurfaces = { viewer.value?.preloadedTextSurfaces().orEmpty() },
        processAheadAllowed = viewModel::textProcessAheadAllowed,
        overlayOrigin = overlayOrigin,
        scope = scope,
    )

    init {
        val settings = viewModel.settingsBindings.filterNotNull().distinctUntilChanged()
        settings
            .flatMapLatest { it.autoScrollSpeed.state.map { speed -> speed.effectiveValue } }
            .distinctUntilChanged()
            .onEach { speed ->
                autoScrollSpeed = speed
                if (isAutoScrollRunning) viewer.value?.updateAutoScrollSpeed(speed)
            }
            .launchIn(scope)
        settings
            .flatMapLatest { it.autoScrollEnabled.state.map { enabled -> enabled.effectiveValue } }
            .distinctUntilChanged()
            .drop(1)
            .onEach { enabled -> if (!enabled) stopAutoScroll(notify = false) }
            .launchIn(scope)
        viewModel.state
            .map { it.isLoadingAdjacentChapter }
            .distinctUntilChanged()
            .onEach { loading -> if (loading) viewModel.showLoadingDialog() else viewModel.closeDialog() }
            .launchIn(scope)
        viewModel.state
            .map { it.viewerChapters }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach(::setChapters)
            .launchIn(scope)
        viewModel.eventFlow
            .onEach(::onEvent)
            .launchIn(scope)
    }

    /**
     * Shows the pages in [newViewer] from now on, in place of the viewer before it, which is destroyed. The chapters
     * may have loaded before any viewer was there to take them, so the new viewer gets those already loaded.
     */
    fun setViewer(newViewer: ReaderViewer) {
        stopAutoScroll(notify = false)
        mutableViewer.value?.destroy()
        mutableViewer.value = newViewer
        viewModel.onViewerChanged()
        if (viewModel.readerSettings.showReadingMode.state.value.effectiveValue) {
            showNotice(ReadingMode.fromPreference(viewModel.getMangaReadingMode()).stringRes)
        }
        reloadChapters()
    }

    private fun reloadChapters() {
        viewModel.state.value.viewerChapters?.let(::setChapters)
    }

    private fun setChapters(viewerChapters: ViewerChapters) {
        viewer.value?.setChapters(viewerChapters)
        onChaptersSet()

        val chapterId = viewerChapters.current.chapter.id
        chapterWebView = null
        scope.launchIO {
            val resolution = viewModel.resolveChapterWebView()
            withUIContext {
                if (viewModel.state.value.currentChapter?.chapter?.id != chapterId) return@withUIContext
                when (resolution) {
                    is EntryChildWebViewResolution.Available -> chapterWebView = resolution
                    is EntryChildWebViewResolution.Failed ->
                        logcat(LogPriority.ERROR, resolution.cause) { "Failed to resolve chapter WebView URL" }
                    else -> Unit
                }
            }
        }
    }

    private fun showNotice(message: StringResource) {
        noticeChannel.trySend(MangaReaderNotice.Resource(message))
    }

    private fun showSpeechFailure(failure: ShortFormSpeechFailure) {
        failure.explanation?.let { explanation ->
            noticeChannel.trySend(MangaReaderNotice.Text(explanation))
            return
        }
        showNotice(
            when (failure) {
                ShortFormSpeechFailure.LanguageUnavailable -> MR.strings.reader_text_speech_language_unavailable
                ShortFormSpeechFailure.ConfigurationRequired -> MR.strings.reader_text_speech_configuration_required
                is ShortFormSpeechFailure.Unavailable -> MR.strings.reader_text_speech_unavailable
                is ShortFormSpeechFailure.PlaybackFailed -> MR.strings.reader_text_speech_failed
            },
        )
    }

    fun toggleTextTranslation() {
        val on = !viewModel.textSession.state.value.active
        textInteraction.setActive(on)
        if (on) viewModel.translationSetup.openWhenNeeded()
    }

    private fun onEvent(event: ReaderViewModel.Event) {
        when (event) {
            ReaderViewModel.Event.ReloadViewerChapters -> reloadChapters()
            ReaderViewModel.Event.StoredTranslationOpened -> {
                viewModel.textSession.setOverlay(true)
                textInteraction.setActive(true)
            }
            is ReaderViewModel.Event.TranslationSpeechFailed -> showSpeechFailure(event.failure)
            is ReaderViewModel.Event.SavedImage -> when (val result = event.result) {
                ReaderViewModel.SaveImageResult.Success -> showNotice(MR.strings.picture_saved)
                is ReaderViewModel.SaveImageResult.Error -> logcat(LogPriority.ERROR, result.error)
            }
            is ReaderViewModel.Event.SetCoverResult -> showNotice(
                when (event.result) {
                    ReaderViewModel.SetAsCoverResult.Success -> MR.strings.cover_updated
                    ReaderViewModel.SetAsCoverResult.AddToLibraryFirst -> MR.strings.notification_first_add_to_library
                    ReaderViewModel.SetAsCoverResult.Error -> MR.strings.notification_cover_update_failed
                },
            )
        }
    }

    fun onResumed() {
        viewModel.chapterMusic.setActive(true)
        viewModel.textSession.resume()
        viewModel.textTranslation.onResume()
        viewModel.startReadTimer()
        checkpointJob?.cancel()
        checkpointJob = scope.launchIO {
            while (isActive) {
                delay(HISTORY_CHECKPOINT_INTERVAL_MS)
                viewModel.checkpointHistory()
            }
        }
    }

    fun onPaused() {
        stopAutoScroll(notify = false)
        checkpointJob?.cancel()
        checkpointJob = null
        viewModel.saveChapterProgress()
        // The clock stops here rather than in the record, which a resume right after could otherwise overtake.
        val timeRead = viewModel.stopReadTimer()
        scope.launchNonCancellable { viewModel.recordTimeRead(timeRead) }
    }

    fun onStopped() {
        viewModel.textTranslationSpeech.stopPlayback()
        viewModel.chapterMusic.setActive(false)
    }

    /** Called when the reader's window closes for good. */
    fun destroy() {
        stopAutoScroll(notify = false)
        mutableViewer.value?.destroy()
    }

    fun setMenuVisibility(visible: Boolean) {
        viewModel.showMenus(visible)
    }

    /** The keyboard on the menu's controls. The reader's screen sets it, once it shows pages. */
    var bars: ViewerBarsFocus? = null

    /** Called from viewers when reading goes on under the menu, which then hides unless the keyboard is on it. */
    fun onReadOnUnderMenu() {
        if (bars?.held != true) setMenuVisibility(false)
    }

    fun toggleMenu() {
        setMenuVisibility(!viewModel.state.value.menuVisible)
    }

    /** Goes to a page of the current chapter; [keepsMenu] leaves the menu showing, for controls used from it. */
    fun moveToPageIndex(index: Int, keepsMenu: Boolean = false) {
        val viewer = viewer.value ?: return
        val page = viewModel.state.value.currentChapter?.pages?.getOrNull(index) ?: return
        viewer.moveToPage(page, keepsMenu)
    }

    fun seekToPage(index: Int) {
        viewModel.jumpHistory.beginSeek(index)
        moveToPageIndex(index, keepsMenu = true)
    }

    fun finishSeek() = viewModel.jumpHistory.finishSeek()

    fun returnToPreviousPosition() = moveWhereFound(keepsMenu = true) { viewModel.returnToPreviousPosition() }

    fun goToProgressOffer() = moveWhereFound(keepsMenu = true) { viewModel.goToProgressOffer() }

    fun loadNextChapter() = moveWhereFound(keepsMenu = false) { viewModel.loadNextChapter() }

    fun loadPreviousChapter() = moveWhereFound(keepsMenu = false) { viewModel.loadPreviousChapter() }

    fun loadChapter(chapterId: Long) = moveWhereFound(keepsMenu = true) { viewModel.loadNavigationChapter(chapterId) }

    /**
     * Goes to the page index [find] gives, once it has loaded the page's chapter, or nowhere when it gives null. When
     * the chapter doesn't load, the page stays and a notice says why, with a retry of the same move.
     */
    private fun moveWhereFound(keepsMenu: Boolean, find: suspend () -> Int?) {
        scope.launch {
            try {
                find()?.let { moveToPageIndex(it, keepsMenu) }
            } catch (e: ChapterOpenException) {
                val onRetry = e.retry?.let { retry -> { moveWhereFound(keepsMenu, retry) } }
                noticeChannel.trySend(
                    MangaReaderNotice.Text(e.message, onRetry, (e.cause as? ReaderLoadException)?.fix),
                )
            }
        }
    }

    fun toggleCropBorders() {
        showNotice(if (viewModel.toggleCropBorders()) MR.strings.on else MR.strings.off)
    }

    fun onPageShown(page: ReaderPage) {
        viewModel.onPageShown(page)
    }

    /**
     * Called from viewers when reading gets to [page], with [facing] beside it while two show; [jumped] when the
     * controls moved there.
     */
    fun onPageSelected(page: ReaderPage, facing: ReaderPage? = null, jumped: Boolean = false) {
        viewModel.onPageSelected(page, facing, jumped)
        textInteraction.refreshSurfaces()
    }

    /** Called from viewers when reading gets to a transition between chapters. */
    fun onTransitionReached(transition: EntryChildTransition<ReaderChapter>) = viewModel.onTransitionReached(transition)

    /**
     * Called from viewers when another page decides the chapter music: the page at the top of a strip, the page read
     * first of those a pager shows, or none for a chapter transition.
     */
    fun onMusicPageShown(page: ReaderPage?) = viewModel.chapterMusic.show(page)

    /** Called from viewers when a page view starts or stops showing an image. */
    fun onPageTextSurfacesChanged() {
        textInteraction.refreshSurfaces()
    }

    /** Opens [page]'s actions: as a menu at [menuAt], a point of the window, or as a sheet when it is null. */
    fun onPageLongTap(page: ReaderPage, menuAt: Offset? = null) {
        viewModel.openPageDialog(page, menuAt)
    }

    /** Runs a key's [command]; the viewer turns or scrolls for the commands about pages. */
    fun onKeyCommand(command: ReaderKeyCommand) {
        when (command) {
            ReaderKeyCommand.NextChapter -> loadNextChapter()
            ReaderKeyCommand.PreviousChapter -> loadPreviousChapter()
            ReaderKeyCommand.ToggleMenu -> toggleMenu()
            ReaderKeyCommand.FirstPage -> moveToPageIndex(0)
            ReaderKeyCommand.LastPage -> {
                val pages = viewModel.state.value.currentChapter?.pages ?: return
                moveToPageIndex(pages.lastIndex)
            }
            ReaderKeyCommand.PageRight,
            ReaderKeyCommand.PageLeft,
            ReaderKeyCommand.NextPage,
            ReaderKeyCommand.PreviousPage,
            ReaderKeyCommand.ZoomIn,
            ReaderKeyCommand.ZoomOut,
            ReaderKeyCommand.ZoomFit,
            -> viewer.value?.onPageKey(command)
        }
    }

    /** Called when an active chapter transition requests its destination. */
    fun requestTransitionChapterLoad(chapter: ReaderChapter) {
        scope.launchIO { viewModel.loadChapterForTransition(chapter) }
    }

    /** Called when the person agrees to the download a transition's destination waits for. */
    fun downloadTransitionChapter(chapter: ReaderChapter) {
        scope.launchIO { viewModel.loadChapterForTransition(chapter, consent = ChapterDownloadConsent.GIVEN) }
    }

    /** Opens what a source needs of the person before a chapter or page loads. The reader's screen sets it. */
    var sourceFixer by mutableStateOf<SourceFixer?>(null)

    /** The move a notice offered a fix for, made again after it. */
    var moveAfterFix: (() -> Unit)? = null

    /**
     * Opens the page at its source of a chapter locked there, such as the next one an end page names; null where the
     * host has no web view. The reader's screen sets it.
     */
    var openLockedChapter by mutableStateOf<((EntryChapter) -> Unit)?>(null)

    /** Loads again what failed, once the person has done what its source needed. */
    fun retryAfterFix() {
        moveAfterFix?.invoke()
        moveAfterFix = null
        viewModel.retryInitialChapter()
        val chapters = viewModel.state.value.viewerChapters ?: return
        listOfNotNull(chapters.previous, chapters.next)
            .filter { it.state is ReaderChapter.State.Error }
            .forEach(::requestTransitionChapterLoad)
        listOfNotNull(chapters.previous, chapters.current, chapters.next).forEach { chapter ->
            chapter.pages.orEmpty().filter { it.neededFix() }.forEach { chapter.pageLoader?.retryPage(it) }
        }
    }

    private fun ReaderPage.neededFix(): Boolean =
        ((status as? Page.State.Error)?.error as? ReaderLoadException)?.fix != null

    /** Stops automatic movement when the viewer detects direct manipulation. */
    fun onViewerDirectManipulation() {
        stopAutoScroll(notify = false)
    }

    /** Whether auto scroll is turned on in the settings and the viewer can scroll by itself. */
    fun supportsAutoScroll(): Boolean {
        val enabled = viewModel.settingsBindings.value?.autoScrollEnabled?.state?.value?.effectiveValue ?: false
        return enabled && viewer.value?.supportsAutoScroll() == true
    }

    fun toggleAutoScroll() {
        if (isAutoScrollRunning) stopAutoScroll() else startAutoScroll()
    }

    private fun startAutoScroll() {
        if (!supportsAutoScroll() || isAutoScrollRunning) return
        viewer.value?.startAutoScroll(autoScrollSpeed)
        isAutoScrollRunning = true
        setMenuVisibility(false)
        showNotice(MR.strings.reader_auto_scroll_enabled)
    }

    private fun stopAutoScroll(notify: Boolean = true) {
        if (!isAutoScrollRunning) return
        viewer.value?.stopAutoScroll()
        isAutoScrollRunning = false
        if (notify) showNotice(MR.strings.reader_auto_scroll_disabled)
    }

    /** Moves running auto scroll's speed level by [delta]. */
    fun changeAutoScrollSpeed(delta: Int) {
        if (!isAutoScrollRunning) return
        val newSpeed = (autoScrollSpeed + delta).coerceIn(MangaReaderSettings.AUTO_SCROLL_SPEED_RANGE)
        if (newSpeed == autoScrollSpeed) return
        autoScrollSpeed = newSpeed
        viewer.value?.updateAutoScrollSpeed(newSpeed)
    }

    private companion object {
        const val HISTORY_CHECKPOINT_INTERVAL_MS = 30_000L
    }
}
