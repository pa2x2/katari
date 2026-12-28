package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.scroll.STICKY_HEADER_KEY_PREFIX
import app.katari.presentation.kit.layout.scroll.VerticalFastScroller
import app.katari.presentation.kit.layout.scroll.drawVerticalScrollbar
import app.katari.presentation.kit.list.DayDate
import app.katari.presentation.kit.list.LocalRowListState
import app.katari.presentation.kit.pointer.LocalWindowHasMouse
import app.katari.presentation.kit.sheet.LocalSheetColumns
import app.katari.presentation.kit.sheet.LocalSheetForm
import app.katari.presentation.kit.sheet.SheetForm
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.currentSurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.launch

/**
 * A scrolling list of rows, such as row group cards, history or sources; use it instead of a `LazyColumn`. However wide
 * the window, the rows stay in a column at most [RowListMaxWidth] wide, so a row's buttons stay near the name they act
 * on; the list still scrolls from anywhere across its width. A screen of rows gets a frame that wide
 * (`ScreenFrame.Rows`); in a wider frame the column keeps to the frame's start edge, under the title. The list keeps
 * clear of the screen's side room itself, so [contentPadding] only adds to it, such as the room under the app bar. With
 * [wrapGroups], a list of row groups whose frame holds two columns of rows fills its width instead: the rows
 * `rowGroupItems` adds wrap into lines across each group's card, while group headers and anything else span the width;
 * in a sheet with two columns of rows its groups always wrap into both. Every list shows a scroll indicator at its edge
 * while it scrolls; [fastScroll] makes that a draggable thumb for long lists, starting [fastScrollTopPadding] down,
 * which a list whose first row runs under a transparent app bar sets to the bar's height. In a window worked with a
 * mouse, every list shows a scrollbar from [fastScrollTopPadding] down instead.
 *
 * [currentRow] is a row of the row group the list starts with that it scrolls to the middle of the view when it opens,
 * such as the chapter being read in a table of contents; where the group's rows wrap into lines, that row's line.
 *
 * In its scope, [RowListScope.stickyRowGroupHeader] keeps a header at the top while its rows scroll, and
 * [RowListScope.stickySearchField] a search field filtering them. [RowListScope.rowsOfDay] adds rows that belong to a
 * day beside their date.
 */
@Composable
fun RowList(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    fastScroll: Boolean = false,
    fastScrollTopPadding: Dp = contentPadding.calculateTopPadding(),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    wrapGroups: Boolean = false,
    currentRow: Int? = null,
    content: RowListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val framedPadding = contentPadding.plusSides(LocalContentSides.current, direction)
    val end = framedPadding.calculateEndPadding(direction)
    val sheetColumns = LocalSheetColumns.current
    BoxWithConstraints(modifier = modifier, propagateMinConstraints = true) {
        val groupColumns = groupColumns(
            width = maxWidth - framedPadding.calculateStartPadding(direction) - end,
            wrapGroups = wrapGroups,
            sheetColumns = sheetColumns,
        )
        val padding = if (groupColumns > 1) framedPadding else framedPadding.inRowColumn(maxWidth, direction)
        val rowsWidth = maxWidth - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction)
        if (currentRow != null) {
            LaunchedEffect(currentRow, groupColumns) { state.scrollToItemInMiddle(currentRow / groupColumns) }
        }
        val columnInset = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
        )
        val dateMargin = dateMargin(rowsWidth, frameMargin = LocalContentSides.current.frameMargin)
        val list = @Composable { listModifier: Modifier ->
            SidesApplied {
                FocusArea(scroller = rememberFocusScroller(state), covered = padding) {
                    CompositionLocalProvider(LocalRowListState provides state) {
                        LazyColumn(
                            modifier = listModifier,
                            state = state,
                            contentPadding = padding,
                            verticalArrangement = verticalArrangement,
                        ) {
                            RowListScopeImpl(this, state, columnInset, groupColumns, rowsWidth, dateMargin).content()
                        }
                    }
                }
            }
        }
        // A panel's list ends at the panel's edge, often on the gap between two cards, so the edge that has more past
        // it gets a line, as a dialog's does
        val panelEdges = LocalSheetForm.current == SheetForm.Panel
        val edges = @Composable { framed: @Composable () -> Unit ->
            if (panelEdges) DialogScrollEdges(state = state, content = framed) else framed()
        }
        if (LocalWindowHasMouse.current) {
            edges {
                ScrollbarFrame(
                    state = state,
                    contentPadding = PaddingValues(
                        top = fastScrollTopPadding,
                        bottom = framedPadding.calculateBottomPadding(),
                        end = end,
                    ),
                ) {
                    list(Modifier)
                }
            }
        } else if (fastScroll) {
            edges {
                VerticalFastScroller(
                    listState = state,
                    topContentPadding = fastScrollTopPadding,
                    endContentPadding = end,
                ) {
                    list(Modifier)
                }
            }
        } else {
            val endPx = with(LocalDensity.current) { end.toPx() }
            edges { list(Modifier.drawVerticalScrollbar(state = state, positionOffsetPx = endPx)) }
        }
    }
}

/**
 * What sits above a [RowList] and stays put while it scrolls, such as a search field over its rows. It keeps to the
 * rows' column and the side room the list keeps clear of, so it lines up with them however the list places them;
 * [wrapGroups] is the list's.
 */
@Composable
fun RowListHeader(modifier: Modifier = Modifier, wrapGroups: Boolean = false, content: @Composable () -> Unit) {
    val direction = LocalLayoutDirection.current
    val sheetColumns = LocalSheetColumns.current
    val sides = LocalContentSides.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val padding = if (groupColumns(maxWidth - sides.start - sides.end, wrapGroups, sheetColumns) > 1) {
            sides.padding
        } else {
            sides.padding.inRowColumn(maxWidth, direction)
        }
        Box(Modifier.padding(padding)) { SidesApplied(content) }
    }
}

private fun groupColumns(width: Dp, wrapGroups: Boolean, sheetColumns: Int): Int = when {
    sheetColumns > 1 -> sheetColumns
    wrapGroups -> (width / WrappedRowMinWidth).toInt().coerceAtLeast(1)
    else -> 1
}

/** The rows of a [RowList]. */
interface RowListScope : LazyListScope {
    /**
     * How far the rows sit in from the list's sides, its content padding and the screen's side room included, so artwork
     * behind the first rows,
     * such as an `ArtworkBackdrop`, can bleed out to the list's edges.
     */
    val columnInset: PaddingValues

    /** How many columns the rows of a row group wrap into: 1 unless the list wraps groups and has room for more. */
    val groupColumns: Int

    /**
     * A header, typically a `RowGroupHeader`, that stays at the top of the list while the rows under it scroll by. It is
     * filled like the surface the list sits on, so the rows don't show through it.
     */
    fun stickyRowGroupHeader(key: String? = null, header: @Composable () -> Unit) {
        stickyHeader(key = key?.let(::stickyKey)) {
            Box(Modifier.fillMaxWidth().background(currentSurfaceContainer())) { header() }
        }
    }

    /**
     * A search field filtering the rows under it, such as a filter sheet's Find a language. It stays at the top of the
     * list as a [stickyRowGroupHeader] does, and focusing it scrolls it there, so what it finds shows under it while an
     * on-screen keyboard covers the lower part of the window.
     */
    fun stickySearchField(key: String, query: String, onQueryChange: (String) -> Unit, placeholder: String)

    /**
     * The [rows] of one day as a row group card, with their [date] large in the margin beside it, such as what was read
     * on a day in History. The date stays in view while the day's rows scroll by. It stands above the card instead
     * where the rows would get too narrow, as on a phone at large text sizes. With [onClickDate] the date opens the
     * day. In the list, the date is one item and each row another.
     */
    fun <T> rowsOfDay(
        key: String,
        rows: List<T>,
        rowKey: (T) -> Any,
        date: @Composable () -> DayDate,
        onClickDate: (() -> Unit)? = null,
        row: @Composable LazyItemScope.(T) -> Unit,
    )
}

private fun stickyKey(key: String): String = STICKY_HEADER_KEY_PREFIX + key

internal class RowListScopeImpl(
    scope: LazyListScope,
    private val state: LazyListState,
    override val columnInset: PaddingValues,
    override val groupColumns: Int,
    // The width between the list's sides that its rows or cards share
    val rowsWidth: Dp,
    private val dateMargin: DateMargin?,
) : RowListScope, LazyListScope by scope {
    override fun stickySearchField(key: String, query: String, onQueryChange: (String) -> Unit, placeholder: String) {
        stickyRowGroupHeader(key = key) {
            val scope = rememberCoroutineScope()
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = placeholder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s)
                    .onFocusChanged { focus ->
                        if (!focus.isFocused) return@onFocusChanged
                        val index = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == stickyKey(key) }?.index
                        if (index != null) scope.launch { state.animateScrollToItem(index) }
                    },
            )
        }
    }

    override fun <T> rowsOfDay(
        key: String,
        rows: List<T>,
        rowKey: (T) -> Any,
        date: @Composable () -> DayDate,
        onClickDate: (() -> Unit)?,
        row: @Composable LazyItemScope.(T) -> Unit,
    ) = rowsOfDay(state, dateMargin, stickyKey(key), rows, rowKey, date, onClickDate, row)
}

/** [this] padding widened at the end so the content between the sides is at most [RowListMaxWidth] across [width]. */
internal fun PaddingValues.inRowColumn(width: Dp, direction: LayoutDirection): PaddingValues {
    val start = calculateStartPadding(direction)
    val end = calculateEndPadding(direction)
    val rest = (width - start - end - RowListMaxWidth).coerceAtLeast(0.dp)
    return PaddingValues(
        start = start,
        top = calculateTopPadding(),
        end = end + rest,
        bottom = calculateBottomPadding(),
    )
}

val RowListMaxWidth = 640.dp

// About a phone's width: rows are laid out for it, so a column of wrapped rows is never narrower
internal val WrappedRowMinWidth = 400.dp
