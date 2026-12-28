package app.katari.presentation.kit.navigation

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.focus.selectedPlace
import app.katari.presentation.kit.layout.HorizontalScrollbarFrame
import app.katari.presentation.kit.layout.animateScrollToItemInMiddle
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import kotlinx.coroutines.flow.first

/**
 * A row of [Tab]s over a fixed set of pages, such as Browse's sections or a sheet's tabs. It scrolls when the
 * tabs don't fit, fading the edge tabs are hidden past, and brings the selected tab into view when it changes
 * elsewhere, such as by swiping the pager.
 * [container] is the surface the row sits on, such as a sheet, so unselected tabs stand out from it.
 */
@Composable
fun TabRow(
    modifier: Modifier = Modifier,
    container: SurfaceContainer = SurfaceContainer.Surface,
    tabs: @Composable () -> Unit,
) {
    TabRow(modifier = modifier, container = container, buttonsFollow = false, tabs = tabs)
}

/**
 * A [TabRow] that [buttonsFollow] on its line, such as a sheet's menu and close button: they bring their own spacing,
 * so the row leaves out its end padding and keeps the room for its tabs. [onTabsWidth] hears the width, in pixels, its
 * tabs and padding take unscrolled.
 */
@Composable
internal fun TabRow(
    modifier: Modifier,
    container: SurfaceContainer,
    buttonsFollow: Boolean,
    onTabsWidth: ((Int) -> Unit)? = null,
    tabs: @Composable () -> Unit,
) {
    val padding = TabRowPadding
    val layoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(
        LocalTabContainer provides container.raised(),
        LocalTabBringsItselfIntoView provides true,
    ) {
        val scrollState = rememberScrollState()
        OneTabStop(modifier) {
            HorizontalScrollbarFrame(
                scrollState,
                Modifier,
                ownMargin = padding.calculateBottomPadding(),
            ) { rowModifier ->
                Row(
                    modifier = rowModifier
                        .selectableGroup()
                        .fadeScrolledEdges(scrollState, Orientation.Horizontal)
                        .horizontalScroll(scrollState)
                        .then(
                            if (onTabsWidth == null) {
                                Modifier
                            } else {
                                // Inside the scroll, past the mouse's scrollbar, which has no width of its own to tell
                                Modifier.layout { measurable, constraints ->
                                    onTabsWidth(measurable.maxIntrinsicWidth(constraints.maxHeight))
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                                }
                            },
                        )
                        .padding(
                            start = padding.calculateStartPadding(layoutDirection),
                            top = padding.calculateTopPadding(),
                            end = if (buttonsFollow) 0.dp else padding.calculateEndPadding(layoutDirection),
                            bottom = padding.calculateBottomPadding(),
                        ),
                    horizontalArrangement = Arrangement.spacedBy(TabGap),
                ) {
                    tabs()
                }
            }
        }
    }
}

/**
 * A scrolling row of tabs over pages whose list the user defines, such as library categories, fading the edge
 * tabs are hidden past. The selected tab is centred when it changes elsewhere, such as by swiping the pager. [tab]
 * draws one [Tab].
 */
@Composable
fun LazyTabRow(
    count: Int,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    tab: @Composable (index: Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in 0..<count) listState.animateScrollToItemInMiddle(selectedIndex)
    }
    OneTabStop(modifier) {
        HorizontalScrollbarFrame(
            listState,
            Modifier,
            ownMargin = TabRowPadding.calculateBottomPadding(),
        ) { rowModifier ->
            LazyRow(
                modifier = rowModifier
                    .selectableGroup()
                    .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = count) }
                    .fadeScrolledEdges(listState, Orientation.Horizontal),
                state = listState,
                contentPadding = TabRowPadding,
                horizontalArrangement = Arrangement.spacedBy(TabGap),
            ) {
                items(count) { index -> CompositionLocalProvider(LocalTabIndex provides index) { tab(index) } }
            }
        }
    }
}

/** One tab of a [TabRow] or a [LazyTabRow]. [count] follows the title, such as the number of entries in a category. */
@Composable
fun Tab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
) {
    TabSurface(selected = selected, onClick = onClick, modifier = modifier) {
        val tone = if (selected) ContentTone.Inherit else ContentTone.Secondary
        Text(title, role = TextRole.Label, tone = tone, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count != null) {
            Text(count.toString(), role = TextRole.Caption, tone = tone, maxLines = 1)
        }
    }
}

@Composable
private fun TabSurface(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val bringsIntoView = LocalTabBringsItselfIntoView.current
    val index = LocalTabIndex.current
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    if (bringsIntoView) {
        // Clear of the faded edge, so a tab brought into view isn't left half faded beside more tabs
        val margin = with(LocalDensity.current) { ScrolledEdgeFade.toPx() }
        LaunchedEffect(selected) {
            if (!selected) return@LaunchedEffect
            val measured = snapshotFlow { size }.first { it != IntSize.Zero }
            requester.bringIntoView(Rect(-margin, 0f, measured.width + margin, measured.height.toFloat()))
        }
    }
    Surface(
        onClick = onClick,
        modifier = modifier
            .then(
                if (bringsIntoView) {
                    Modifier
                        .onSizeChanged { size = it }
                        .bringIntoViewRequester(requester)
                } else {
                    Modifier
                },
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
                if (index != null) collectionItemInfo = CollectionItemInfo(0, 1, index, 1)
            },
        container = if (selected) SurfaceContainer.Selected else LocalTabContainer.current,
        shape = KatariTheme.shapes.medium,
        focusPlace = selectedPlace(selected),
    ) {
        Row(
            modifier = Modifier
                // Drawn as wide as what can be pressed, or a short title such as All would leave a wider gap beside it
                .widthIn(min = KatariTheme.sizes.touchTarget)
                .heightIn(min = TabHeight)
                .padding(horizontal = TabSidePadding),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

/** Where a tab is in a row that only has the ones near its edges; a screen reader would count from the first of those. */
private val LocalTabIndex = staticCompositionLocalOf<Int?> { null }

/** An unselected tab's fill: one step above the surface the row sits on. */
private fun SurfaceContainer.raised(): SurfaceContainer = when (this) {
    SurfaceContainer.High, SurfaceContainer.Highest -> SurfaceContainer.Highest
    else -> SurfaceContainer.High
}

private val LocalTabContainer = staticCompositionLocalOf { SurfaceContainer.High }

/**
 * Inside a [TabRow] the selected tab scrolls itself into view; [LazyTabRow] scrolls by index instead, as its tabs
 * may not be composed yet.
 */
private val LocalTabBringsItselfIntoView = staticCompositionLocalOf { false }

// The first tab's edge lines up with the cards below it, on a screen or in a sheet
private val TabRowPadding
    @Composable get() = PaddingValues(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.xs)

private val TabHeight = 36.dp

// Close-set, so a panel's tabs fit beside its buttons and a phone's sheet holds the player's four
private val TabSidePadding = 10.dp

private val TabGap = 4.dp
