package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.viewer.chrome.ui.bars.ReaderChrome
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBar
import app.katari.entry.viewer.chrome.ui.bars.readerBarsFadeSpec
import app.katari.entry.viewer.chrome.ui.bars.readerBarsSlideSpec
import app.katari.entry.viewer.chrome.ui.position.ReaderReturnPositionBar
import app.katari.presentation.kit.navigation.viewerSidesPadding
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.components.ChapterNavigatorType

@Composable
internal fun ReaderAppBars(
    visible: Boolean,

    mangaTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    onClickTopAppBar: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    childWebView: EntryChildWebViewResolution.Available?,
    onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
    webViewActions: List<EntryChildWebViewAction>,
    onShiftPages: (() -> Unit)?,

    chapterNavigatorType: ChapterNavigatorType,
    verticalNavigatorHeight: Float,
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    currentPage: Int,
    totalPages: Int,
    onPageIndexChange: (Int) -> Unit,
    onPageIndexChangeFinished: () -> Unit,
    returnPositionAvailable: Boolean,
    onReturnToPreviousPosition: () -> Unit,
    onDismissReturnPosition: () -> Unit,

    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    showAutoScrollToggle: Boolean,
    autoScrollActive: Boolean,
    onClickAutoScroll: () -> Unit,
    musicOffered: Boolean,
    musicOn: Boolean,
    onClickMusic: () -> Unit,
    onClickChapterNavigation: () -> Unit,
    textTranslationActive: Boolean,
    onClickTextTranslation: (() -> Unit)?,
    upscalingActive: Boolean,
    upscalingPage: Boolean,
    onClickUpscaling: () -> Unit,
    onClickSettings: () -> Unit,
    menuBounds: ReaderMenuBounds,
) {
    ReaderChrome(
        visible = visible,
        topBar = {
            ReaderTopBar(
                modifier = with(menuBounds) {
                    Modifier
                        .measuresTopMenu()
                        .clickable(onClick = onClickTopAppBar)
                },
                mangaTitle = mangaTitle,
                chapterTitle = chapterTitle,
                navigateUp = navigateUp,
                bookmarked = bookmarked,
                onToggleBookmarked = onToggleBookmarked,
                childWebView = childWebView,
                onChildWebViewAction = onChildWebViewAction,
                webViewActions = webViewActions,
                onShiftPages = onShiftPages,
            )
        },
        middleContent = {
            if (!chapterNavigatorType.isHorizontal()) {
                val sliderOnLeft = chapterNavigatorType == ChapterNavigatorType.VERTICAL_LEFT
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (sliderOnLeft) LayoutDirection.Ltr else LayoutDirection.Rtl,
                ) {
                    Row(modifier = Modifier.fillMaxSize().viewerSidesPadding()) {
                        val slide = readerBarsSlideSpec<IntOffset>()
                        val fade = readerBarsFadeSpec<Float>()
                        AnimatedVisibility(
                            visible = visible,
                            enter = slideInHorizontally(slide) { if (sliderOnLeft) -it else it } + fadeIn(fade),
                            exit = slideOutHorizontally(slide) { if (sliderOnLeft) -it else it } + fadeOut(fade),
                        ) {
                            Row {
                                Spacer(modifier = Modifier.width(KatariTheme.spacing.m))
                                Box(
                                    modifier = Modifier.fillMaxHeight(),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    ChapterNavigator(
                                        modifier = Modifier.fillMaxHeight(verticalNavigatorHeight),
                                        type = chapterNavigatorType,
                                        onNextChapter = onNextChapter,
                                        enabledNext = enabledNext,
                                        onPreviousChapter = onPreviousChapter,
                                        enabledPrevious = enabledPrevious,
                                        currentPage = currentPage,
                                        totalPages = totalPages,
                                        onPageIndexChange = onPageIndexChange,
                                        onPageIndexChangeFinished = onPageIndexChangeFinished,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        bottomBar = {
            ReaderChromeBottomBar(
                modifier = with(menuBounds) { Modifier.measuresBottomMenu() },
                attached = {
                    if (returnPositionAvailable) {
                        ReaderReturnPositionBar(
                            onReturn = onReturnToPreviousPosition,
                            onDismiss = onDismissReturnPosition,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                },
                position = if (chapterNavigatorType.isHorizontal()) {
                    {
                        ChapterNavigator(
                            type = chapterNavigatorType,
                            onNextChapter = onNextChapter,
                            enabledNext = enabledNext,
                            onPreviousChapter = onPreviousChapter,
                            enabledPrevious = enabledPrevious,
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onPageIndexChange = onPageIndexChange,
                            onPageIndexChangeFinished = onPageIndexChangeFinished,
                        )
                    }
                } else {
                    null
                },
            ) {
                ReaderBottomBarActions(
                    readingMode = readingMode,
                    onClickReadingMode = onClickReadingMode,
                    orientation = orientation,
                    onClickOrientation = onClickOrientation,
                    showOrientation = currentWindowLayout().honoursOrientationRequests,
                    cropEnabled = cropEnabled,
                    onClickCropBorder = onClickCropBorder,
                    showAutoScrollToggle = showAutoScrollToggle,
                    autoScrollActive = autoScrollActive,
                    onClickAutoScroll = onClickAutoScroll,
                    musicOffered = musicOffered,
                    musicOn = musicOn,
                    onClickMusic = onClickMusic,
                    onClickChapterNavigation = onClickChapterNavigation,
                    textTranslationActive = textTranslationActive,
                    onClickTextTranslation = onClickTextTranslation,
                    upscalingActive = upscalingActive,
                    upscalingPage = upscalingPage,
                    onClickUpscaling = onClickUpscaling,
                    onClickSettings = onClickSettings,
                )
            }
        },
    )
}
