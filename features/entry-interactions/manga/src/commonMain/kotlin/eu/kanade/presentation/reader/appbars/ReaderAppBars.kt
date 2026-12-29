package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.viewer.chrome.ui.bars.ReaderChrome
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBar
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeTopBar
import app.katari.entry.viewer.chrome.ui.bars.readerBarsFadeSpec
import app.katari.entry.viewer.chrome.ui.bars.readerBarsSlideSpec
import app.katari.entry.viewer.chrome.ui.position.ReaderReturnPositionBar
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.presentation.kit.navigation.viewerSidesPadding
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.components.ChapterNavigatorType

@Composable
internal fun ReaderAppBars(
    visible: Boolean,

    mangaTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    onClickTopAppBar: () -> Unit,
    tools: ViewerToolsState<MangaReaderTool>,
    toolItems: List<ViewerToolItem<MangaReaderTool>>,
    bars: ViewerBarsFocus,

    chapterNavigatorType: ChapterNavigatorType,
    verticalNavigatorHeight: Float,
    /** Null, as [onPreviousChapter], for a title that is always one chapter. */
    onNextChapter: (() -> Unit)?,
    enabledNext: Boolean,
    onPreviousChapter: (() -> Unit)?,
    enabledPrevious: Boolean,
    /** Read only by the bar showing the position, so turning a page recomposes nothing while the bars are hidden. */
    currentPage: () -> Int,
    totalPages: Int,
    onPageIndexChange: (Int) -> Unit,
    onPageIndexChangeFinished: () -> Unit,
    returnPositionAvailable: Boolean,
    onReturnToPreviousPosition: () -> Unit,
    onDismissReturnPosition: () -> Unit,
    menuBounds: ReaderMenuBounds,
) {
    // A title of one chapter and one page has nowhere to go
    val showsPosition = totalPages > 1 || onNextChapter != null || onPreviousChapter != null
    ReaderChrome(
        visible = visible,
        tools = tools,
        toolItems = toolItems,
        bars = bars,
        topBar = {
            ReaderChromeTopBar(
                title = mangaTitle,
                onOpenTitle = onClickTopAppBar,
                navigateUp = navigateUp,
                tools = tools,
                toolItems = toolItems,
                modifier = with(menuBounds) { Modifier.measuresTopMenu() },
                subtitle = chapterTitle,
            )
        },
        middleContent = {
            if (showsPosition && !chapterNavigatorType.isHorizontal()) {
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
                                        currentPage = currentPage(),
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
                tools = tools,
                toolItems = toolItems,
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
                position = if (showsPosition && chapterNavigatorType.isHorizontal()) {
                    {
                        ChapterNavigator(
                            type = chapterNavigatorType,
                            onNextChapter = onNextChapter,
                            enabledNext = enabledNext,
                            onPreviousChapter = onPreviousChapter,
                            enabledPrevious = enabledPrevious,
                            currentPage = currentPage(),
                            totalPages = totalPages,
                            onPageIndexChange = onPageIndexChange,
                            onPageIndexChangeFinished = onPageIndexChangeFinished,
                        )
                    }
                } else {
                    null
                },
            )
        },
    )
}
