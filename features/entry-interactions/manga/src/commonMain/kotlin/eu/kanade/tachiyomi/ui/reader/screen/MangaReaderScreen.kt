package eu.kanade.tachiyomi.ui.reader.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import app.katari.entry.interactions.manga.reader.image.enhancement.HeldPagesMessage
import app.katari.entry.interactions.manga.reader.image.enhancement.MissingModelsMessage
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.manga.reader.text.ui.MangaReaderTextFeatures
import app.katari.entry.interactions.reader.eink.EInkRefreshHost
import app.katari.entry.interactions.reader.eink.eInkRefreshRows
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.interactions.runtime.usage.ProvideReadingSessionReport
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.rememberChildUnlocking
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadDialog
import app.katari.entry.interactions.viewer.single.ViewedSingleTitleRequests
import app.katari.entry.ui.downloads.DeleteDownloadResultsDialog
import app.katari.entry.ui.downloads.DownloadResultWording
import app.katari.entry.ui.source.rememberSourceFixer
import app.katari.entry.viewer.chrome.ui.bars.viewerSubtitle
import app.katari.entry.viewer.chrome.ui.handoff.ProgressOfferNote
import app.katari.entry.viewer.chrome.ui.position.ReaderPageIndicator
import app.katari.entry.viewer.chrome.ui.position.ReaderUnderPages
import app.katari.entry.viewer.chrome.ui.position.navigatorRunsRightToLeft
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.rememberViewerToolsState
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.presentation.kit.dialog.ProgressDialog
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.ScreenMessagesOverlay
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.presentation.kit.focus.ViewerBarsTabStop
import app.katari.presentation.kit.focus.rememberViewerBarsFocus
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.presentation.reader.ReaderChapterNavigationSheet
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.presentation.reader.ReaderPageActionsDialog
import eu.kanade.presentation.reader.ReaderPageActionsMenu
import eu.kanade.presentation.reader.appbars.ReaderAppBars
import eu.kanade.presentation.reader.appbars.ReaderMenuBounds
import eu.kanade.presentation.reader.appbars.mangaReaderToolItems
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.presentation.reader.settings.MangaReaderSettingsPanel
import eu.kanade.tachiyomi.data.database.models.numberLabel
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupErrorScreen
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupLoadingScreen
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Everything the reader draws over the pages: the startup screens, the page number, the colour and brightness
 * overlays, the controls, the text features, the reader's sheets and dialogs and its messages. The viewer
 * showing the pages is under it, and [controller] drives it.
 */
@Composable
internal fun MangaReaderScreen(controller: MangaReaderController, host: MangaReaderScreenHost) {
    ProvideReadingSessionReport(controller.viewModel.sessionReport) { Screen(controller, host) }
}

@Composable
private fun Screen(controller: MangaReaderController, host: MangaReaderScreenHost) {
    val viewModel = controller.viewModel
    val state by viewModel.state.collectAsState()
    val singleTitle by viewModel.singleTitle.title.collectAsState()
    val messages = rememberScreenMessages()
    val sourceFixer = rememberSourceFixer(controller::retryAfterFix)
    SideEffect { controller.sourceFixer = sourceFixer }
    val openLockedChapter = rememberChildUnlocking(
        unlocking = viewModel.childUnlocking,
        openWebView = { page: EntryChildWebViewResolution.Available ->
            host.onOpenWebView(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, page)
        }.takeIf { EntryChildWebViewAction.OPEN_IN_WEB_VIEW in host.webViewActions },
    )
    SideEffect { controller.openLockedChapter = openLockedChapter }
    val menuBounds = remember { ReaderMenuBounds() }
    // Before the notices are collected, so it holds the screen's messages by the time the first one comes
    ReaderMessages(state.menuVisible, menuBounds)
    val retry by rememberUpdatedState(stringResource(MR.strings.action_retry))
    LaunchedEffect(controller, sourceFixer) {
        controller.notices.collect { notice ->
            when (notice) {
                is MangaReaderNotice.Resource -> messages.show(notice.message)
                is MangaReaderNotice.Text -> messages.show(
                    message = notice.message,
                    long = true,
                    action = notice.fix?.let(sourceFixer::action)?.let { fix ->
                        MessageAction(fix.label) {
                            controller.moveAfterFix = notice.onRetry
                            fix.onClick()
                        }
                    } ?: notice.onRetry?.let { MessageAction(retry, it) },
                )
            }
        }
    }
    when (val startup = state.startupState) {
        is ReaderStartupState.Loading -> {
            ReaderStartupLoadingScreen(startup.step, host.onClose)
            ChapterDownloadDialog(
                viewModel.downloadQuestion,
                MR.strings.download_chapter_question,
                onCancel = host.onClose,
            )
            return
        }
        is ReaderStartupState.Failed -> {
            ReaderStartupErrorScreen(
                failure = startup,
                singleTitle = singleTitle?.displayTitle,
                onRetry = viewModel::retryInitialChapter,
                onClose = host.onClose,
                sourceFixer = sourceFixer,
            )
            return
        }
        ReaderStartupState.Ready -> Unit
    }
    val settings = viewModel.settingsBindings.collectAsState().value ?: return
    ChapterDownloadDialog(viewModel.downloadQuestion, MR.strings.download_chapter_question)
    MissingModelsMessage(viewModel.pageEnhancement, messages)
    HeldPagesMessage(viewModel.pageEnhancement, messages)
    val effectiveReadingMode by viewModel.effectiveReadingMode.collectAsState()
    val settingsScreenModel = remember(settings) {
        ReaderSettingsScreenModel(
            effectiveReadingMode = viewModel.effectiveReadingMode,
            settings = settings,
            pageEnhancement = viewModel.pageEnhancement,
            onChangeReadingMode = viewModel::setMangaReadingMode,
            onChangeOrientation = viewModel::setMangaOrientationType,
        )
    }

    val bars = rememberViewerBarsFocus(
        visible = state.menuVisible,
        tabLabel = stringResource(MR.strings.reader_shortcut_go_through_menu),
        onShow = { controller.setMenuVisibility(true) },
        onHide = { controller.setMenuVisibility(false) },
    )
    DisposableEffect(controller, bars) {
        controller.bars = bars
        onDispose { controller.bars = null }
    }
    val tools = rememberViewerToolsState(MangaReaderTool.catalogue, viewModel.toolLayout)

    Box(modifier = Modifier.fillMaxSize()) {
        PageNumber(controller, settings, state)
        ContentOverlay(settings)
        EInkRefreshHost(controller.eInkRefresh)
        AppBars(controller, host, settings, state, effectiveReadingMode, tools, bars, menuBounds)
        MangaReaderTextFeatures(controller, state.menuVisible, menuBounds, host.onOpenLink, host.clipboard)
        // Under the controls while they show, which cover where it sits
        val offer = state.progressOffer
        if (offer != null && !state.menuVisible) {
            ProgressOfferNote(
                deviceName = offer.deviceName,
                place = if (singleTitle == null) {
                    stringResource(MR.strings.sync_handoff_position_page, offer.chapterName, offer.pageIndex + 1)
                } else {
                    stringResource(MR.strings.chapter_progress, offer.pageIndex + 1)
                },
                onGoThere = controller::goToProgressOffer,
                onDismiss = viewModel::dismissProgressOffer,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(KatariTheme.spacing.l),
            )
        }
        // After the messages, so Tab goes to theirs first, as it does to what is on the pages
        ViewerBarsTabStop(bars)
        MangaReaderSettingsPanel(
            visible = state.dialog is ReaderViewModel.Dialog.Settings,
            initialSection = (state.dialog as? ReaderViewModel.Dialog.Settings)?.section,
            showsImageEnhancement = (state.dialog as? ReaderViewModel.Dialog.Settings)?.showsImageEnhancement == true,
            title = state.manga?.displayTitle,
            onDismissRequest = viewModel::closeDialog,
            onOpenDefaultSettings = host.onOpenDefaultSettings,
            onArrangeTools = tools::startArranging,
            onShowMenus = { controller.setMenuVisibility(true) },
            onHideMenus = { controller.setMenuVisibility(false) },
            screenModel = settingsScreenModel,
            sharedSettingsRegistry = host.sharedSettingsRegistry,
            deviceControls = host.deviceControls,
            // Asked here, in the reader's window: the sheet is a window of its own, without the cutout.
            hasDisplayCutout = host.deviceControls.hasDisplayCutout(),
            eInkRefreshRows = eInkRefreshRows(controller.eInkRefresh),
        )
    }

    ViewedSingleTitleRequests(viewModel.singleTitle, host.onOpenEntry, host.onOpenRelated)
    val onDismissRequest = viewModel::closeDialog
    when (val dialog = state.dialog) {
        is ReaderViewModel.Dialog.Loading -> ProgressDialog(message = stringResource(MR.strings.loading))
        is ReaderViewModel.Dialog.Settings -> Unit
        is ReaderViewModel.Dialog.ChapterNavigation -> ReaderChapterNavigationSheet(
            presentation = dialog.presentation,
            currentChapterId = state.currentChapter?.chapter?.id,
            onChapterClick = controller::loadChapter,
            onDismissRequest = onDismissRequest,
        )
        is ReaderViewModel.Dialog.PageActions -> {
            val onCopy = { viewModel.shareImage(host.context, copyToClipboard = true) }
                .takeIf { viewModel.offersPageCopying }
            val onShare = { viewModel.shareImage(host.context, copyToClipboard = false) }
                .takeIf { viewModel.offersPageSharing }
            val onSave = { viewModel.saveImage(host.context) }.takeIf { viewModel.offersPageSaving }
            val menuAt = dialog.menuAt
            if (menuAt != null) {
                ReaderPageActionsMenu(menuAt, onDismissRequest, viewModel::setAsCover, onCopy, onShare, onSave)
            } else {
                ReaderPageActionsDialog(onDismissRequest, viewModel::setAsCover, onCopy, onShare, onSave)
            }
        }
        is ReaderViewModel.Dialog.DeleteTranslation -> DeleteDownloadResultsDialog(
            wording = DownloadResultWording.Translations,
            name = dialog.name,
            count = 1,
            titles = 1,
            sharing = dialog.sharing,
            onDismissRequest = onDismissRequest,
            onConfirm = { viewModel.deleteStoredTranslation(dialog.chapter) },
        )
        null -> Unit
    }
}

/** The screen's messages over everything the reader draws, clear of the bottom menu while it shows. */
@Composable
private fun ReaderMessages(menuVisible: Boolean, menuBounds: ReaderMenuBounds) {
    var bottom by remember { mutableFloatStateOf(0f) }
    val menuTop = menuBounds.bottomMenuTop?.takeIf { menuVisible }
    val clearance = with(LocalDensity.current) { (menuTop?.let { bottom - it } ?: 0f).coerceAtLeast(0f).toDp() }
    ScreenMessagesOverlay(
        modifier = Modifier
            .zIndex(1f)
            .onGloballyPositioned { bottom = it.positionInRoot().y + it.size.height }
            .padding(bottom = clearance),
    )
}

/**
 * The current page's number over the pages, for a viewer whose pages carry none of their own and never face, with the
 * upscaling sparkle while the page upscales, which shows even with page numbers turned off.
 */
@Composable
private fun PageNumber(
    controller: MangaReaderController,
    settings: MangaReaderSettingsBindings,
    state: ReaderViewModel.State,
) {
    val showPageNumber by settings.showPageNumber.state.collectAsState()
    val upscales by controller.viewModel.pageEnhancement.enhancingPage.collectAsState()
    val viewer by controller.viewer.collectAsState()
    if (state.menuVisible || viewer?.pagesCarryNumbers == true) return
    Box(modifier = Modifier.fillMaxSize()) {
        ReaderUnderPages(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            val currentPage by controller.viewModel.currentPage.collectAsState()
            ReaderPageIndicator(
                currentPage,
                state.totalPages,
                Modifier.align(Alignment.Center),
                upscales = upscales,
                showsNumber = showPageNumber.effectiveValue,
            )
        }
    }
}

@Composable
private fun ContentOverlay(settings: MangaReaderSettingsBindings) {
    val colorOverlayEnabled by settings.colorFilter.state.collectAsState()
    val colorOverlay by settings.colorFilterValue.state.collectAsState()
    val colorOverlayMode by settings.colorFilterMode.state.collectAsState()
    ReaderContentOverlay(
        brightness = settings.brightness(),
        color = colorOverlay.effectiveValue.takeIf { colorOverlayEnabled.effectiveValue },
        colorBlendMode = MangaReaderSettings.colorFilterBlendMode(colorOverlayMode.effectiveValue),
    )
}

@Composable
private fun AppBars(
    controller: MangaReaderController,
    host: MangaReaderScreenHost,
    settings: MangaReaderSettingsBindings,
    state: ReaderViewModel.State,
    effectiveReadingMode: ReadingMode,
    tools: ViewerToolsState<MangaReaderTool>,
    bars: ViewerBarsFocus,
    menuBounds: ReaderMenuBounds,
) {
    val viewModel = controller.viewModel
    if (!viewModel.sourcesInitialized.collectAsState().value) return
    val viewer by controller.viewer.collectAsState()

    val cropBorderPaged by settings.cropBorders.state.collectAsState()
    val cropBorderWebtoon by settings.cropBordersWebtoon.state.collectAsState()
    val autoScrollFeatureEnabled by settings.autoScrollEnabled.state.collectAsState()
    val isPagerType = effectiveReadingMode.type == ReadingMode.ViewerType.Pager
    val cropEnabled = if (isPagerType) cropBorderPaged.effectiveValue else cropBorderWebtoon.effectiveValue
    val showAutoScrollToggle = autoScrollFeatureEnabled.effectiveValue && viewer?.supportsAutoScroll() == true

    val textState by viewModel.textSession.state.collectAsState()
    val music by viewModel.chapterMusic.state.collectAsState()
    val upscalingPreset by settings.pictureEnhancement.preset.state.collectAsState()
    val upscalingPage by viewModel.pageEnhancement.enhancingPage.collectAsState()
    val verticalNavigatorModes by settings.verticalNavigator.state.collectAsState()
    val verticalNavigator = verticalNavigatorModes.effectiveValue.contains(effectiveReadingMode)
    val verticalNavigatorOnLeft by settings.verticalNavigatorOnLeft.state.collectAsState()
    val verticalNavigatorHeight by settings.verticalNavigatorHeight.state.collectAsState()

    val currentPage = viewModel.currentPage.collectAsState()
    val singleTitle by viewModel.singleTitle.title.collectAsState()
    val isSeries = singleTitle == null
    val toolItems = mangaReaderToolItems(
        singleTitle = singleTitle,
        onToggleLibrary = viewModel.singleTitle::toggleLibrary,
        bookmarked = state.bookmarked,
        onToggleBookmarked = viewModel::toggleChapterBookmark,
        readingMode = ReadingMode.fromPreference(viewModel.getMangaReadingMode(resolveDefault = false)),
        onClickReadingMode = { viewModel.openSettingsDialog(ReaderSettingsSection.Reading) },
        orientation = ReaderOrientation.fromPreference(viewModel.getMangaOrientation(resolveDefault = false)),
        onClickOrientation = { viewModel.openSettingsDialog(ReaderSettingsSection.Screen) },
        showOrientation = currentWindowLayout().honoursOrientationRequests,
        cropEnabled = cropEnabled,
        onClickCropBorder = controller::toggleCropBorders,
        autoScrollAvailable = showAutoScrollToggle,
        autoScrollActive = controller.isAutoScrollRunning,
        onClickAutoScroll = controller::toggleAutoScroll,
        musicOffered = music.offered,
        musicOn = music.on,
        onClickMusic = viewModel.chapterMusic::toggle,
        onClickChapterNavigation = viewModel::openChapterNavigationDialog,
        textTranslationActive = textState.active,
        onClickTextTranslation = controller::toggleTextTranslation,
        upscalingActive = upscalingPreset.effectiveValue.isNotEmpty(),
        upscalingPage = upscalingPage,
        onClickUpscaling = viewModel::openImageEnhancementSettings,
        onClickSettings = { viewModel.openSettingsDialog() },
        onShiftPages = viewer?.takeIf { state.showsTwoPages }?.let { it::shiftPages },
        childWebView = controller.chapterWebView,
        webViewActions = host.webViewActions,
        onChildWebViewAction = host.onOpenWebView,
    )

    val mangaTitle = state.manga?.displayTitle
    val chapter = state.currentChapter?.chapter
    val navigatorRightToLeft = navigatorRunsRightToLeft(
        pagesRightToLeft = (effectiveReadingMode == ReadingMode.RIGHT_TO_LEFT)
            .takeIf { effectiveReadingMode.direction == ReadingMode.Direction.Horizontal },
    )
    ReaderAppBars(
        visible = state.menuVisible,

        mangaTitle = mangaTitle,
        chapterTitle = viewerSubtitle(
            title = mangaTitle,
            name = chapter?.name?.takeIf { isSeries },
            number = chapter?.numberLabel,
            numberLabel = MR.strings.display_mode_chapter,
        ),
        navigateUp = host.onClose,
        onClickTopAppBar = host.onOpenEntry,
        tools = tools,
        toolItems = toolItems,
        bars = bars,

        chapterNavigatorType = when {
            !verticalNavigator && navigatorRightToLeft -> ChapterNavigatorType.HORIZONTAL_RTL
            !verticalNavigator -> ChapterNavigatorType.HORIZONTAL_LTR
            verticalNavigatorOnLeft.effectiveValue -> ChapterNavigatorType.VERTICAL_LEFT
            else -> ChapterNavigatorType.VERTICAL_RIGHT
        },
        verticalNavigatorHeight = verticalNavigatorHeight.effectiveValue / 100f,
        onNextChapter = controller::loadNextChapter.takeIf { isSeries },
        enabledNext = state.viewerChapters?.next != null,
        onPreviousChapter = controller::loadPreviousChapter.takeIf { isSeries },
        enabledPrevious = state.viewerChapters?.previous != null,
        currentPage = { currentPage.value },
        totalPages = state.totalPages,
        onPageIndexChange = controller::seekToPage,
        onPageIndexChangeFinished = controller::finishSeek,
        returnPositionAvailable = viewModel.jumpHistory.returnTarget != null,
        onReturnToPreviousPosition = controller::returnToPreviousPosition,
        onDismissReturnPosition = viewModel.jumpHistory::dismiss,
        menuBounds = menuBounds,
    )
}
