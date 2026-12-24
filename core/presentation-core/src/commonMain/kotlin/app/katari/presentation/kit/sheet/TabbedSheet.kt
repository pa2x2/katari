package app.katari.presentation.kit.sheet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.fastForEachIndexed
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.navigation.Tab
import app.katari.presentation.kit.navigation.TabRow
import app.katari.presentation.kit.pager.HorizontalPager
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * A sheet of settings split into [tabs], each titled by [tabTitle], such as a library's filter, sort and display
 * options. Where it opens as a panel wide enough for every page side by side, the pages are columns under their titles
 * instead of tabs. Each page scrolls on its own; the sheet keeps the height of the tallest page it has shown, so nothing moves
 * under the finger when a page gets shorter. It opens at the tab of its kind, the enum [tabs] are, shown last while the
 * app runs. [menu] fills an overflow menu beside the tabs and receives a callback that closes it.
 */
@Composable
inline fun <reified T : Enum<T>> TabbedSheet(
    noinline onDismissRequest: () -> Unit,
    tabs: List<T>,
    noinline tabTitle: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    noinline menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    backdrop: SheetBackdrop = SheetBackdrop.Dimmed,
    snackbarHostState: SnackbarHostState? = null,
    noinline content: @Composable ColumnScope.(tab: T) -> Unit,
) {
    TabbedSheet(T::class, onDismissRequest, tabs, tabTitle, modifier, menu, backdrop, snackbarHostState, content)
}

@PublishedApi
@Composable
internal fun <T : Enum<T>> TabbedSheet(
    kind: KClass<T>,
    onDismissRequest: () -> Unit,
    tabs: List<T>,
    tabTitle: @Composable (T) -> String,
    modifier: Modifier,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)?,
    backdrop: SheetBackdrop,
    snackbarHostState: SnackbarHostState?,
    content: @Composable ColumnScope.(tab: T) -> Unit,
) {
    val pagerState = rememberTabPagerState(kind, tabs)
    Sheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        // Room for the pages side by side
        frame = ScreenFrame.Wide,
        capHeight = true,
        backdrop = backdrop,
        snackbarHostState = snackbarHostState,
    ) {
        val rowEnd: @Composable RowScope.() -> Unit = {
            menu?.let { OverflowMenu(content = it) }
            SheetCloseButton()
        }
        val tabTitles = tabs.map { tabTitle(it) }
        BoxWithConstraints {
            if (LocalSheetForm.current == SheetForm.Panel && tabsFitAsColumns(tabs.size, maxWidth)) {
                TabColumns(tabTitles = tabTitles, rowEnd = rowEnd) { page -> content(tabs[page]) }
            } else {
                Column {
                    TabPages(
                        tabTitles = tabTitles,
                        pagerState = pagerState,
                        fill = false,
                        buttonsFollow = menu != null || LocalSheetClose.current != null,
                        rowEnd = rowEnd,
                    ) { page ->
                        content(tabs[page])
                    }
                }
            }
        }
    }
}

/**
 * Tabs over pages that each scroll on their own, with [rowEnd] after the tabs on their line, such as a sheet's menu and
 * close button ([buttonsFollow] when it holds any). With [fill] the pages take the room left in a full-height panel;
 * without it they keep the height of the tallest page shown, so nothing moves under the finger when a page gets
 * shorter. [onLineWidth] hears the width the tabs and [rowEnd] need to fit on their line, such as for a panel that
 * grows to hold them.
 */
@Composable
internal fun ColumnScope.TabPages(
    tabTitles: List<String>,
    pagerState: PagerState,
    fill: Boolean,
    buttonsFollow: Boolean,
    rowEnd: @Composable RowScope.() -> Unit,
    onLineWidth: ((Dp) -> Unit)? = null,
    content: @Composable ColumnScope.(page: Int) -> Unit,
) {
    val motion = KatariTheme.motion
    val scope = rememberCoroutineScope()
    val pagerScrollLock = remember { TabbedSheetPagerScrollLock() }
    val contentBringIntoViewSpec = LocalBringIntoViewSpec.current
    val density = LocalDensity.current
    var tallestPagerHeight by remember { mutableStateOf(Dp.Unspecified) }
    val pageHeight = if (fill) Dp.Unspecified else tallestPagerHeight

    // What the line needs whatever width it is given: the tabs unscrolled, then the buttons
    var tabsWidth by remember { mutableIntStateOf(0) }
    var buttonsWidth by remember { mutableIntStateOf(0) }
    if (onLineWidth != null) {
        val lineWidth = with(density) { (tabsWidth + buttonsWidth).toDp() }
        SideEffect { onLineWidth(lineWidth) }
    }
    Row {
        TabRow(
            modifier = Modifier.weight(1f),
            container = SurfaceContainer.High,
            buttonsFollow = buttonsFollow,
            onTabsWidth = onLineWidth?.let { { width -> tabsWidth = width } },
        ) {
            tabTitles.fastForEachIndexed { index, title ->
                Tab(
                    title = title,
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.scrollToPage(index) } },
                )
            }
        }
        Row(
            modifier = if (onLineWidth == null) Modifier else Modifier.onSizeChanged { buttonsWidth = it.width },
            content = rowEnd,
        )
    }
    CompositionLocalProvider(
        LocalTabbedSheetPagerScrollLock provides pagerScrollLock,
        LocalBringIntoViewSpec provides if (pagerScrollLock.isLocked) {
            NoOpBringIntoViewSpec
        } else {
            contentBringIntoViewSpec
        },
    ) {
        HorizontalPager(
            modifier = if (fill) {
                Modifier.weight(1f)
            } else {
                Modifier
                    // Ahead of the height it keeps, which would otherwise be that of the bounce past the end
                    .animateContentSize(motion.move())
                    .heightIn(min = pageHeight)
                    .onSizeChanged { size ->
                        val height = with(density) { size.height.toDp() }
                        if (tallestPagerHeight == Dp.Unspecified || height > tallestPagerHeight) {
                            tallestPagerHeight = height
                        }
                    }
            },
            state = pagerState,
            beyondViewportPageCount = (tabTitles.size - 1).coerceAtLeast(0),
            verticalAlignment = Alignment.Top,
            userScrollEnabled = !pagerScrollLock.isLocked,
        ) { page ->
            // Keep normal focus relocation inside the page's vertical scroller.
            CompositionLocalProvider(LocalBringIntoViewSpec provides contentBringIntoViewSpec) {
                val scroll = rememberScrollState()
                FocusArea(scroller = rememberFocusScroller(scroll)) {
                    Column(
                        modifier = Modifier
                            // Covers the pager below short content, so a wheel or touchpad swipe there turns pages
                            .then(if (fill) Modifier.fillMaxHeight() else Modifier.heightIn(min = pageHeight))
                            .verticalScroll(scroll)
                            .padding(top = KatariTheme.spacing.s, bottom = KatariTheme.spacing.m),
                    ) {
                        content(page)
                    }
                }
            }
        }
    }
}

private object NoOpBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}
