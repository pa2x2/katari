package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.entry.interactions.book.document.reader.font.BookDocumentReaderFonts
import app.katari.entry.interactions.book.document.reader.handoff.BookProgressOffer
import app.katari.entry.interactions.book.document.reader.input.BookDocumentKeyCommand
import app.katari.entry.interactions.book.document.reader.input.BookDocumentMovement
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.input.BookDocumentTextSizePill
import app.katari.entry.interactions.book.document.reader.input.BookDocumentTextSizeZoom
import app.katari.entry.interactions.book.document.reader.input.bookDocumentKeyCommands
import app.katari.entry.interactions.book.document.reader.input.textSizeWheel
import app.katari.entry.interactions.book.document.reader.navigation.BookDocumentJumpHistory
import app.katari.entry.interactions.book.document.reader.navigation.BookDocumentNavigationTarget
import app.katari.entry.interactions.book.document.reader.navigation.BookDocumentSeekControls
import app.katari.entry.interactions.book.document.reader.navigation.BookDocumentSeekState
import app.katari.entry.interactions.book.document.reader.navigation.documentNavigationPresentation
import app.katari.entry.interactions.book.document.reader.navigation.hasContents
import app.katari.entry.interactions.book.document.reader.navigation.sectionStep
import app.katari.entry.interactions.book.document.reader.search.BookDocumentBookSearch
import app.katari.entry.interactions.book.document.reader.search.BookDocumentBookSearchSheet
import app.katari.entry.interactions.book.document.reader.search.BookDocumentChapterSearch
import app.katari.entry.interactions.book.document.reader.search.BookDocumentChapterSearchMatching
import app.katari.entry.interactions.book.document.reader.search.BookDocumentSearchMatch
import app.katari.entry.interactions.book.document.reader.search.LocalBookDocumentSearchMarks
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderAppearancePage
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderControlsPage
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderPagingSettings
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderScreenPage
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderSettingBindings
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderTextPage
import app.katari.entry.interactions.book.document.reader.theme.BookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentReaderPalette
import app.katari.entry.interactions.book.document.reader.theme.bookDocumentReaderPalette
import app.katari.entry.interactions.book.document.reader.tools.bookReaderToolItems
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentChapterGroupTitles
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentChapterTransitionMode
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentEntryCompleted
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentLockedChapters
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentShownTransitions
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentShowsLanguages
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentSingleTitleEnd
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.book.document.reader.vertical.rememberBookDocumentUprightGlyphs
import app.katari.entry.interactions.book.reader.BookReaderDependencies
import app.katari.entry.interactions.book.reader.BookReaderFooterRow
import app.katari.entry.interactions.book.reader.BookReaderProgress
import app.katari.entry.interactions.book.reader.BookReaderScaffold
import app.katari.entry.interactions.book.reader.layout.bookReaderPageInsets
import app.katari.entry.interactions.book.reader.selection.BookSelectionActionCoordinator
import app.katari.entry.interactions.book.reader.speech.BookShortFormSpeechOwner
import app.katari.entry.interactions.book.reader.speech.BookShortFormSpeechPhase
import app.katari.entry.interactions.book.reader.translation.BookAutomaticTranslationPreferences
import app.katari.entry.interactions.book.reader.translation.bookTranslationLanguageDetails
import app.katari.entry.interactions.reader.eink.EInkRefreshHost
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.eInkRefreshRows
import app.katari.entry.interactions.reader.navigation.EntryReaderNavigationSheet
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.viewer.ShownEntryChildTransitions
import app.katari.entry.interactions.viewer.single.FinishedSingleTitle
import app.katari.entry.interactions.viewer.single.ViewedSingleTitle
import app.katari.entry.viewer.chrome.ui.bars.ReaderChrome
import app.katari.entry.viewer.chrome.ui.handoff.ProgressOfferNote
import app.katari.entry.viewer.chrome.ui.tools.rememberViewerToolsState
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import app.katari.entry.viewer.settings.ui.ReaderSettingsPanel
import app.katari.entry.viewer.settings.ui.ReaderSharedSettingDetails
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.EditNote
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.feedback.ScreenMessagesOverlay
import app.katari.presentation.kit.feedback.SnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.focus.ViewerBarsTabStop
import app.katari.presentation.kit.focus.rememberViewerBarsFocus
import app.katari.presentation.kit.focus.tabLeadsToBars
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.ReadingPaletteTheme
import app.katari.translation.ui.presentation.TranslationResultSpeechPhase
import app.katari.translation.ui.presentation.TranslationResultSpeechState
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
internal fun BookDocumentReaderScreen(
    state: BookDocumentReaderState,
    visualChapterProgression: FloatState,
    settingBindings: BookDocumentReaderSettingBindings,
    fonts: BookDocumentReaderFonts,
    bookSearch: BookDocumentBookSearch,
    selectionCoordinator: BookSelectionActionCoordinator?,
    keys: BookDocumentReaderKeys,
    eInkRefresh: EInkRefreshState,
    singleTitle: ViewedSingleTitle,
    host: BookDocumentReaderHost,
    dependencies: BookReaderDependencies,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    jumpHistory: BookDocumentJumpHistory,
    onReturn: () -> Unit,
    onReadAgain: () -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onNavigationSelected: (BookDocumentNavigationTarget) -> Unit,
    onRevealSearchMatch: (BookDocumentSearchMatch) -> Unit,
    onBookSearchResultSelected: (BookDocumentNavigationTarget) -> Unit,
    onChromeToggle: () -> Unit,
    onChromeVisibleChange: (Boolean) -> Unit,
    onUserScrollStarted: () -> Unit,
    onReadOn: () -> Unit,
    onNavigationVisibilityChange: (Boolean) -> Unit,
    onSettingsVisibilityChange: (Boolean) -> Unit,
    onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
    onToggleBookmark: () -> Unit,
    onHideText: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    progressOffer: BookProgressOffer?,
    onGoToProgressOffer: () -> Unit,
    onDismissProgressOffer: () -> Unit,
    onAnchorMissing: (String) -> Unit,
    onInternalLinkClick: (
        BookDocumentSection<EntryChapter>,
        app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget,
    ) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onAuxiliaryDismiss: () -> Unit,
    onChapterSelectionRetry: () -> Unit,
    onChapterSelectionDismiss: () -> Unit,
) {
    val seekState = remember { BookDocumentSeekState() }
    SideEffect { seekState.setVisible(state.chromeVisible) }
    val chapterTransitionModeSetting by settingBindings.chapterTransitionMode.state.collectAsState()
    val themeSetting by settingBindings.theme.state.collectAsState()
    val publisherStylesSetting by settingBindings.publisherStyles.state.collectAsState()
    val textSizeSetting by settingBindings.textSize.state.collectAsState()
    val fontSetting by settingBindings.font.state.collectAsState()
    val lineSpacingSetting by settingBindings.lineSpacing.state.collectAsState()
    val paragraphSpacingSetting by settingBindings.paragraphSpacing.state.collectAsState()
    val firstLineIndentSetting by settingBindings.firstLineIndent.state.collectAsState()
    val letterSpacingSetting by settingBindings.letterSpacing.state.collectAsState()
    val textWeightSetting by settingBindings.textWeight.state.collectAsState()
    val wordSpacingSetting by settingBindings.wordSpacing.state.collectAsState()
    val hyphenationSetting by settingBindings.hyphenation.state.collectAsState()
    val readingsSetting by settingBindings.readings.state.collectAsState()
    val verticalText by settingBindings.verticalText.collectAsState()
    val uprightGlyphs = rememberBookDocumentUprightGlyphs()
    val marginsSetting by settingBindings.margins.state.collectAsState()
    val textAlignmentSetting by settingBindings.textAlignment.state.collectAsState()
    val showTextSelectionMenuSetting by settingBindings.showTextSelectionMenu.state.collectAsState()
    val showReadingProgressSetting by settingBindings.showReadingProgress.state.collectAsState()
    val showTimeAndBatterySetting by settingBindings.showTimeAndBattery.state.collectAsState()
    val showStatusBarSetting by settingBindings.showStatusBar.state.collectAsState()
    val readingModeSetting by settingBindings.readingMode.state.collectAsState()
    val paged = readingModeSetting.effectiveValue != BookDocumentReadingMode.SCROLL
    val showsProgress = showReadingProgressSetting.effectiveValue
    // The status bar shows the time and battery already.
    val showsTimeAndBattery = showTimeAndBatterySetting.effectiveValue &&
        !(dependencies.deviceControls.systemBars && showStatusBarSetting.effectiveValue)
    val readingProgressStyleSetting by settingBindings.readingProgressStyle.state.collectAsState()
    val readerPalette = bookDocumentReaderPalette(themeSetting.effectiveValue)
    val authoredStyling = remember(readerPalette, publisherStylesSetting.effectiveValue) {
        BookDocumentAuthoredStyling(readerPalette, publisherStylesSetting.effectiveValue)
    }
    val focusManager = LocalFocusManager.current
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var pendingNavigation by remember { mutableStateOf<BookDocumentNavigationTarget?>(null) }
    val search = remember { BookDocumentChapterSearch() }
    val searching = search.query != null
    var bookSearchVisible by remember { mutableStateOf(false) }
    val closeSearch: () -> Unit = {
        bookSearchVisible = false
        search.close()?.takeUnless(seekState::sharesPage)?.let(jumpHistory::offerReturn)
    }
    val bars = rememberViewerBarsFocus(
        visible = state.chromeVisible || searching,
        tabLabel = stringResource(MR.strings.reader_shortcut_go_through_menu),
        onShow = { onChromeVisibleChange(true) },
        onHide = { onChromeVisibleChange(false) },
    )
    // On the bars the keyboard stays where it is, to go on from there
    val leaveText = { if (!bars.held) focusManager.clearFocus(force = true) }
    val currentOnNavigationSelected by rememberUpdatedState { target: BookDocumentNavigationTarget ->
        leaveText()
        onNavigationSelected(target)
    }
    val scope = rememberCoroutineScope()
    val textSizeZoom = remember(settingBindings.textSize, scope) {
        BookDocumentTextSizeZoom(settingBindings.textSize, scope)
    }
    val movement = when {
        readingModeSetting.effectiveValue != BookDocumentReadingMode.SCROLL -> BookDocumentMovement.PAGES
        verticalText -> BookDocumentMovement.SCROLLING_SIDEWAYS
        else -> BookDocumentMovement.SCROLLING
    }
    SideEffect { keys.movement = movement }
    keys.ScreenCommands { command ->
        when (command) {
            // Section by section, as the position bar's buttons step
            BookDocumentKeyCommand.NextChapter ->
                seekState.section?.let { state.sectionStep(it, forward = true) }?.let(currentOnNavigationSelected)
            BookDocumentKeyCommand.PreviousChapter ->
                seekState.section?.let { state.sectionStep(it, forward = false) }?.let(currentOnNavigationSelected)
            BookDocumentKeyCommand.ToggleMenu -> onChromeToggle()
            BookDocumentKeyCommand.TextSizeUp -> textSizeZoom.step(1)
            BookDocumentKeyCommand.TextSizeDown -> textSizeZoom.step(-1)
            BookDocumentKeyCommand.TextSizeReset -> textSizeZoom.reset()
            BookDocumentKeyCommand.SearchChapter -> if (!searching) search.open(jumpHistory.location)
            // Searching every chapter needs something to search for, which the chapter's search bar takes first
            BookDocumentKeyCommand.SearchBook -> when {
                !searching -> search.open(jumpHistory.location)
                !search.query.isNullOrBlank() -> bookSearchVisible = true
            }
            BookDocumentKeyCommand.NextMatch -> if (searching) search.step(true)?.let(onRevealSearchMatch)
            BookDocumentKeyCommand.PreviousMatch -> if (searching) search.step(false)?.let(onRevealSearchMatch)
            else -> Unit
        }
    }

    // The settings panel covers the reader's own messages, so translation announcements go to it while it is open.
    val settingsSnackbarHostState = remember { SnackbarHostState() }
    // Where the settings open: a quick button's section, or null for where they were last
    var settingsSection by remember { mutableStateOf<ReaderSettingsSection?>(null) }
    val openSettings: (ReaderSettingsSection?) -> Unit = { section ->
        settingsSection = section
        onSettingsVisibilityChange(true)
    }
    val translationSnackbarHostState = if (state.settingsVisible) settingsSnackbarHostState else snackbarHostState
    val tools = rememberViewerToolsState(BookReaderTool.catalogue, dependencies.settingsProvider.toolLayout)
    val viewedTitle by singleTitle.title.collectAsState()
    val toolItems = bookReaderToolItems(
        singleTitle = viewedTitle,
        onToggleLibrary = singleTitle::toggleLibrary,
        bookmarked = state.currentChapterId in state.bookmarkedChapterIds,
        onToggleBookmark = onToggleBookmark,
        onOpenSearch = { search.open(jumpHistory.location) },
        readingMode = readingModeSetting.effectiveValue,
        onClickReadingMode = { openSettings(ReaderSettingsSection.Reading) },
        hasContents = state.hasContents,
        onClickTableOfContents = { onNavigationVisibilityChange(true) },
        onClickSettings = { openSettings(null) },
        childWebView = state.childWebView,
        webViewActions = host.webViewActions,
        onChildWebViewAction = onChildWebViewAction,
    )
    val currentOnReadAgain by rememberUpdatedState(onReadAgain)
    val singleTitleEnd: (@Composable (Modifier) -> Unit)? = remember(singleTitle, state.singleTitle) {
        if (state.singleTitle) {
            { modifier -> FinishedSingleTitle(singleTitle, read = true, onAgain = { currentOnReadAgain() }, modifier) }
        } else {
            null
        }
    }
    val currentOnChromeToggle by rememberUpdatedState(onChromeToggle)
    val currentOnHideText by rememberUpdatedState(onHideText)
    val observeSelections = selectionCoordinator?.observeSelections?.collectAsState()?.value == true
    val automaticTranslationEnabled =
        selectionCoordinator?.automaticTranslationEnabled?.collectAsState()?.value == true
    val speechState = selectionCoordinator?.speechState?.collectAsState()?.value
    val activeSelectionSpeech = speechState?.owner as? BookShortFormSpeechOwner.Selection
    val translationSpeechState = when (val owner = speechState?.owner) {
        is BookShortFormSpeechOwner.TranslationResult -> TranslationResultSpeechState(
            activeTarget = owner.target,
            phase = when (speechState.phase) {
                BookShortFormSpeechPhase.Preparing -> TranslationResultSpeechPhase.Preparing
                BookShortFormSpeechPhase.Speaking -> TranslationResultSpeechPhase.Speaking
                BookShortFormSpeechPhase.Idle -> error("Idle speech cannot have an owner")
            },
        )
        is BookShortFormSpeechOwner.Selection,
        null,
        -> TranslationResultSpeechState()
    }
    val textInteraction = remember(
        selectionCoordinator,
        observeSelections,
        automaticTranslationEnabled,
        activeSelectionSpeech?.identity,
        rootPosition,
        showTextSelectionMenuSetting.effectiveValue,
        dependencies.textClipboard,
    ) {
        BookDocumentTextInteraction(
            observeSelections = observeSelections,
            rootPositionInWindow = rootPosition,
            onSelection = { selection ->
                when (selection) {
                    is BookDocumentTextSelection.Changed -> selectionCoordinator?.submitSelection(selection)
                    is BookDocumentTextSelection.Cleared ->
                        selectionCoordinator?.clearSelection(selection.ownerIdentity)
                }
            },
            isReaderTapBlocked = { selectionCoordinator?.isTranslationActive() == true },
            onBlockedReaderTap = { selectionCoordinator?.dismissTranslation() },
            onNonLinkTap = { _, _ ->
                if (selectionCoordinator?.dismissTranslationOnReaderTap() != true) {
                    currentOnChromeToggle()
                }
            },
            copyText = dependencies.textClipboard::copy,
            openLink = { url -> dependencies.linkOpener.open(host.context, url) },
            showTextSelectionMenu =
            dependencies.deviceControls.textSelectionToolbar && showTextSelectionMenuSetting.effectiveValue,
            selectionMenuOnRightClick = !dependencies.deviceControls.textSelectionToolbar,
            selectionActions = if (observeSelections) {
                buildSet {
                    if (dependencies.ttsHostActions.isOffered) add(BookDocumentSelectionAction.Listen)
                    if (!automaticTranslationEnabled) add(BookDocumentSelectionAction.Translate)
                }
            } else {
                emptySet()
            },
            activeSpeechSelectionIdentity = activeSelectionSpeech?.identity,
            onSelectionAction = { ownerIdentity, selectionIdentity, action ->
                selectionCoordinator?.performAction(ownerIdentity, selectionIdentity, action)
            },
            onHideText = { currentOnHideText(it) },
        )
    }

    val shownTransitions = remember { ShownEntryChildTransitions(EntryChapter::id) }
    CompositionLocalProvider(
        LocalBookDocumentTextInteraction provides textInteraction,
        LocalBookDocumentTypography provides BookDocumentTypography(
            textScale = textSizeSetting.effectiveValue / 100f,
            lineSpacing = lineSpacingSetting.effectiveValue,
            paragraphSpacing = paragraphSpacingSetting.effectiveValue,
            firstLineIndent = firstLineIndentSetting.effectiveValue,
            letterSpacing = letterSpacingSetting.effectiveValue,
            textWeight = textWeightSetting.effectiveValue,
            wordSpacing = wordSpacingSetting.effectiveValue,
            margins = marginsSetting.effectiveValue,
            alignment = textAlignmentSetting.effectiveValue,
            hyphenation = hyphenationSetting.effectiveValue,
            font = fonts.family(fontSetting.effectiveValue),
            readings = readingsSetting.effectiveValue,
        ),
        LocalBookDocumentReaderPalette provides readerPalette,
        LocalBookDocumentAuthoredStyling provides authoredStyling,
        LocalBookDocumentChapterTransitionMode provides chapterTransitionModeSetting.effectiveValue,
        LocalBookDocumentShownTransitions provides shownTransitions,
        LocalBookDocumentChapterGroupTitles provides state.chapterGroupTitles,
        LocalBookDocumentLockedChapters provides state.readingOrder::lockedAfter,
        LocalBookDocumentShowsLanguages provides state.readingOrder.showsLanguages,
        LocalBookDocumentEntryCompleted provides state.entryCompleted,
        LocalBookDocumentSingleTitleEnd provides singleTitleEnd,
        LocalBookDocumentSearchMarks provides search.marks,
        LocalBookDocumentVerticalText provides uprightGlyphs.takeIf { verticalText },
    ) {
        ReadingPaletteTheme(
            palette = readerPalette.takeUnless { themeSetting.effectiveValue == BookDocumentReaderTheme.App },
        ) {
            BookReaderScaffold(
                progress = if (showsProgress && !paged) {
                    BookReaderProgress.Chapter(
                        value = visualChapterProgression,
                        style = readingProgressStyleSetting.effectiveValue,
                        activeColor = readerPalette.progress,
                        trackColor = readerPalette.fill,
                    )
                } else {
                    null
                },
                pagesCarryFooter = paged,
                showTimeAndBattery = showsTimeAndBattery,
                powerSource = dependencies.powerSource,
                clockFormat = dependencies.clockFormat,
                translationController = selectionCoordinator?.translationController,
                textClipboard = dependencies.textClipboard,
                openLink = { url -> dependencies.linkOpener.open(host.context, url) },
                translationSpeechState = translationSpeechState,
                onTranslationSpeechToggle = selectionCoordinator?.takeIf {
                    dependencies.ttsHostActions.isOffered
                }?.let { it::toggleTranslationSpeech },
                onTranslationPopupBoundsChanged = host.onTranslationPopupBoundsChanged,
                translationSnackbarHostState = translationSnackbarHostState,
                onRootPositionInWindow = { rootPosition = it },
                modifier = Modifier
                    .fillMaxSize()
                    .background(readerPalette.background),
                content = {
                    BookDocumentReaderViewport(
                        settings = settingBindings,
                        pageFooter = { progress ->
                            BookReaderFooterRow(
                                progress = progress.takeIf { showsProgress },
                                showsTimeAndBattery = showsTimeAndBattery,
                                powerSource = dependencies.powerSource,
                                clockFormat = dependencies.clockFormat,
                                modifier = Modifier.hiddenUnderChrome(state.chromeVisible),
                            )
                        },
                        pageFooterShows = showsProgress || showsTimeAndBattery,
                        onSeekPages = seekState::updatePages,
                        onViewportLocation = {
                            seekState.observe(it)
                            onViewportLocation(it)
                        },
                        chromeVisible = state.chromeVisible,
                        keys = keys,
                        eInkRefresh = eInkRefresh,
                        currentChapter = state.window.current,
                        currentChapterId = state.currentChapterId,
                        window = state.window,
                        loadedSections = state.loadedSections,
                        loadStates = state.loadStates,
                        navigationRequest = state.navigationRequest,
                        textSizePercent = textSizeSetting.effectiveValue,
                        onLocation = onLocation,
                        onChapterBoundaryReached = onChapterBoundaryReached,
                        onTransitionRetry = onTransitionRetry,
                        onChapterEndObservation = onChapterEndObservation,
                        onAnchorMissing = onAnchorMissing,
                        onInternalLinkClick = onInternalLinkClick,
                        onExternalLinkClick = onExternalLinkClick,
                        onScrollStarted = {
                            // With the keyboard on the bars they stay as pages turn under them
                            if (searching || !bars.held) onChromeVisibleChange(false)
                        },
                        onUserScrollStarted = {
                            seekState.cancelSeek()
                            onUserScrollStarted()
                        },
                        onReadOn = onReadOn,
                        onReaderTap = {
                            if (selectionCoordinator?.dismissTranslationOnReaderTap() != true) {
                                currentOnChromeToggle()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .tabLeadsToBars(bars)
                            .textSizeWheel(textSizeZoom)
                            .windowInsetsPadding(bookReaderPageInsets),
                    )
                    state.chapterSelection?.let { selection ->
                        BookDocumentChapterSelectionFeedback(
                            selection = selection,
                            onRetry = onChapterSelectionRetry,
                            onDismiss = onChapterSelectionDismiss,
                        )
                    }
                },
                overlay = { progressIndicator ->
                    ReaderChrome(
                        // Searching keeps the bar with the query up while the reader scrolls to each match.
                        visible = state.chromeVisible || searching,
                        tools = tools,
                        toolItems = toolItems,
                        bars = bars,
                        retainBars = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .bookDocumentKeyCommands(
                                keys = keys,
                                enabled = bars.held && !bars.arrowsLeaveContent && !searching,
                            ),
                        persistentBottomContent = {
                            Box(Modifier.hiddenUnderChrome(state.chromeVisible)) {
                                progressIndicator()
                            }
                        },
                        topBar = {
                            BookDocumentReaderTopBar(
                                state = state,
                                search = search,
                                onStepSearch = { forward -> search.step(forward)?.let(onRevealSearchMatch) },
                                onSearchAllChapters = { bookSearchVisible = true },
                                onCloseSearch = closeSearch,
                                tools = tools,
                                toolItems = toolItems,
                                onOpenEntry = host.onOpenEntry,
                                onClose = host.onClose,
                            )
                        },
                        bottomBar = {
                            if (!searching) {
                                BookDocumentSeekControls(
                                    seekState,
                                    state,
                                    readingModeSetting.effectiveValue,
                                    jumpHistory,
                                    onNavigate = currentOnNavigationSelected,
                                    onReturn = onReturn,
                                    tools = tools,
                                    toolItems = toolItems,
                                )
                            }
                        },
                    )
                    // Over the chrome and the footer: the whole panel is flashed, as the device's own full refresh
                    // redraws the whole window
                    EInkRefreshHost(eInkRefresh)
                    BookDocumentTextSizePill(textSizeZoom, Modifier.align(Alignment.Center))
                    // Under the controls while they show, which cover where it sits
                    if (progressOffer != null && !state.chromeVisible) {
                        ProgressOfferNote(
                            deviceName = progressOffer.deviceName,
                            place = stringResource(MR.strings.percent, progressOffer.percent).let { percent ->
                                if (state.singleTitle) {
                                    percent
                                } else {
                                    stringResource(MR.strings.list_pair, progressOffer.chapter.name, percent)
                                }
                            },
                            onGoThere = onGoToProgressOffer,
                            onDismiss = onDismissProgressOffer,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .safeDrawingPadding()
                                .padding(KatariTheme.spacing.l),
                        )
                    }
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = KatariTheme.sizes.touchTarget + KatariTheme.spacing.s)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                ),
                            ),
                    )
                    // The reader has no Scaffold to show the screen's messages, which would otherwise wait for the screen
                    // under it. Where there is no screen, as in Android's activity, they are toasts and this draws nothing.
                    ScreenMessagesOverlay(
                        modifier = Modifier.padding(bottom = KatariTheme.sizes.touchTarget + KatariTheme.spacing.s),
                    )
                    // After the messages, so Tab goes to theirs first, as it does to what is on the pages
                    ViewerBarsTabStop(bars)
                    ReaderSettingsPanel(
                        visible = state.settingsVisible,
                        scope = state.entryTitle,
                        sharedSettingsRegistry = dependencies.sharedSettingsRegistry,
                        settingsSurfaceId = BookDocumentReaderProcessor.SETTINGS_SURFACE_ID,
                        capabilities = BookDocumentReaderProcessor.CAPABILITIES,
                        settingBindings = settingBindings.entryBindings,
                        sharedSettingBindings = settingBindings.sharedSettings,
                        sections = BookSettingsSections,
                        initialSection = settingsSection,
                        onDismissRequest = { onSettingsVisibilityChange(false) },
                        onOpenDefaultSettings = host.onOpenDefaultSettings,
                        onArrangeTools = {
                            onSettingsVisibilityChange(false)
                            tools.startArranging()
                        },
                        arrangeToolsReach = stringResource(MR.strings.viewer_setting_for_every_book),
                        sharedSettingDetails = selectionCoordinator?.translationController?.let { controller ->
                            mapOf(
                                BookAutomaticTranslationPreferences.AUTOMATIC_SELECTION_SETTING_ID to
                                    bookTranslationLanguageDetails(
                                        controller.hostCoordinator,
                                        controller.declaredLanguage,
                                    ),
                            )
                        }.orEmpty() + mapOf(
                            StandardReaderSharedSettingIds.EInkScreen to ReaderSharedSettingDetails(
                                rows = eInkRefreshRows(eInkRefresh),
                            ),
                        ),
                        snackbarHostState = settingsSnackbarHostState,
                        menuItems = { close ->
                            DropdownMenuItem(
                                label = stringResource(MR.strings.pref_book_text_rules),
                                onClick = {
                                    close()
                                    host.onOpenTextRules()
                                },
                                icon = MaterialSymbols.Rounded.EditNote,
                            )
                        },
                    ) { section, sharedRows ->
                        when (section) {
                            ReaderSettingsSection.Reading -> BookDocumentReaderPagingSettings(
                                settingBindings,
                                sharedRows,
                            )
                            ReaderSettingsSection.Appearance -> BookDocumentReaderAppearancePage(settingBindings)
                            ReaderSettingsSection.Text -> BookDocumentReaderTextPage(settingBindings, fonts)
                            ReaderSettingsSection.Controls -> BookDocumentReaderControlsPage(
                                bindings = settingBindings,
                                deviceControls = dependencies.deviceControls,
                                sharedRows = sharedRows,
                            )
                            ReaderSettingsSection.Screen -> BookDocumentReaderScreenPage(
                                bindings = settingBindings,
                                progressStyleAvailable = movement.scrolls,
                                deviceControls = dependencies.deviceControls,
                                sharedRows = sharedRows,
                            )
                            ReaderSettingsSection.Translation -> Unit
                        }
                    }
                },
            )

            BookDocumentChapterSearchMatching(
                search = search,
                chapterId = state.currentChapterId,
                sections = state.loadedSections[state.currentChapterId]?.sections,
                onReveal = onRevealSearchMatch,
            )
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = searching,
                onBackCompleted = closeSearch,
            )
            if (bookSearchVisible) {
                BookDocumentBookSearchSheet(
                    query = search.query.orEmpty(),
                    oneChapter = state.hasOneChapter,
                    bookSearch = bookSearch,
                    onResultClick = { result ->
                        bookSearchVisible = false
                        search.showResult(result)?.let(onRevealSearchMatch)
                            ?: onBookSearchResultSelected(result.target)
                    },
                    onDismissRequest = { bookSearchVisible = false },
                )
            }

            LaunchedEffect(state.navigationVisible, pendingNavigation) {
                val target = pendingNavigation ?: return@LaunchedEffect
                if (state.navigationVisible) return@LaunchedEffect
                withFrameNanos { }
                leaveText()
                withFrameNanos { }
                pendingNavigation = null
                currentOnNavigationSelected(target)
            }

            if (state.navigationVisible) {
                val navigation = remember(
                    state.navigationPresentation,
                    state.publicationNavigation,
                    state.currentChapterId,
                    state.navigationLocator,
                    state.loadedSections,
                ) { state.documentNavigationPresentation() }
                EntryReaderNavigationSheet(
                    visible = true,
                    rows = navigation.rows,
                    selectedIndex = navigation.selectedIndex,
                    onItemClick = { pendingNavigation = it },
                    onDismissRequest = { onNavigationVisibilityChange(false) },
                )
            }
            state.auxiliarySection?.let { section ->
                BookDocumentReferenceSheet(section, onAuxiliaryDismiss, onInternalLinkClick, onExternalLinkClick)
            }
        }
    }
}

private val BookSettingsSections = setOf(
    ReaderSettingsSection.Reading,
    ReaderSettingsSection.Appearance,
    ReaderSettingsSection.Text,
    ReaderSettingsSection.Controls,
    ReaderSettingsSection.Screen,
)

/**
 * Hides the footer while the chrome's bottom bar, which shows the progress itself, covers it. It keeps its size, so the
 * pages that make room for it stay as they are.
 */
private fun Modifier.hiddenUnderChrome(chromeVisible: Boolean): Modifier =
    graphicsLayer { alpha = if (chromeVisible) 0f else 1f }
        .then(if (chromeVisible) Modifier.clearAndSetSemantics { } else Modifier)
