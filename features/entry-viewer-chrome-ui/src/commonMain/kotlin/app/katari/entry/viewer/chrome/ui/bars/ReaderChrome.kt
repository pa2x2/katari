package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateInt
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolDragPreview
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsArrangingPanel
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsArrangingScrim
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.presentation.kit.focus.viewerBars
import app.katari.presentation.kit.window.stableNavigationBars

/**
 * Animated reader chrome shared by processor-owned reader implementations. While its [tools] are arranged, the bars
 * stay up over shaded pages, with the arranging panel between them. [bars] is the keyboard on them, for which the reader
 * places the tab stop that brings them up.
 */
@Composable
fun <T : Enum<T>> ReaderChrome(
    visible: Boolean,
    tools: ViewerToolsState<T>,
    toolItems: List<ViewerToolItem<T>>,
    bars: ViewerBarsFocus,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    middleContent: @Composable BoxScope.() -> Unit = {},
    persistentBottomContent: @Composable () -> Unit = {},
    // Retained bars keep middleContent's layout size fixed while their layers slide offscreen.
    retainBars: Boolean = false,
) {
    var bottomBarHeight by remember { mutableIntStateOf(0) }
    val slide = readerBarsSlideSpec<IntOffset>()
    val fade = readerBarsFadeSpec<Float>()
    val contentSlide = readerBarsSlideSpec<Int>()
    val navigationBarHeight = WindowInsets.stableNavigationBars.getBottom(LocalDensity.current)
    val chromeTransition = updateTransition(
        targetState = visible || tools.arranging,
        label = "readerChrome",
    )
    val persistentBottomContentOffset by chromeTransition.animateInt(
        transitionSpec = { contentSlide },
        label = "readerPersistentBottomContentOffset",
    ) { chromeVisible ->
        if (chromeVisible) {
            (bottomBarHeight - navigationBarHeight).coerceAtLeast(0)
        } else {
            0
        }
    }

    Box(modifier = modifier.fillMaxHeight().viewerBars(bars)) {
        ViewerToolsArrangingScrim(tools)
        Column(modifier = Modifier.fillMaxHeight()) {
            if (retainBars) {
                ReaderChromeRetainedBar(chromeTransition, fromTop = true, content = topBar)
            } else {
                chromeTransition.AnimatedVisibility(
                    visible = { it },
                    enter = slideInVertically(slide) { -it } + fadeIn(fade),
                    exit = slideOutVertically(slide) { -it } + fadeOut(fade),
                    content = { topBar() },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                middleContent()
                ViewerToolsArrangingPanel(
                    tools,
                    toolItems,
                    Modifier.align(Alignment.Center),
                )
            }

            if (retainBars) {
                ReaderChromeRetainedBar(
                    chromeTransition,
                    fromTop = false,
                    modifier = Modifier.onSizeChanged { bottomBarHeight = it.height },
                    content = bottomBar,
                )
            } else {
                chromeTransition.AnimatedVisibility(
                    visible = { it },
                    enter = slideInVertically(slide) { it } + fadeIn(fade),
                    exit = slideOutVertically(slide) { it } + fadeOut(fade),
                    content = {
                        Box(modifier = Modifier.onSizeChanged { bottomBarHeight = it.height }) {
                            bottomBar()
                        }
                    },
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { translationY = -persistentBottomContentOffset.toFloat() },
            contentAlignment = Alignment.Center,
        ) {
            persistentBottomContent()
        }
        ViewerToolDragPreview(tools)
    }
}
