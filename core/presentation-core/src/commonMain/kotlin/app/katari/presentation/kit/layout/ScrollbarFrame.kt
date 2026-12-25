package app.katari.presentation.kit.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.pointer.LocalWindowHasMouse
import app.katari.presentation.kit.theme.KatariTheme

/**
 * [content], a lazy grid scrolled by [state], with the scrollbar of a window worked with a mouse at its end edge,
 * kept inside [contentPadding] so it doesn't run under the bars the grid scrolls beneath. A touch window gets [content]
 * as it is.
 */
@Composable
fun ScrollbarFrame(
    state: LazyGridState,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    ScrollbarOverlay(state, contentPadding, scrollbar = { source, modifier ->
        GridScrollbar(state, source, modifier)
    }, content = content)
}

/** [content], a lazy list scrolled by [state], with a scrollbar as for a grid. */
@Composable
fun ScrollbarFrame(
    state: LazyListState,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    ScrollbarOverlay(state, contentPadding, scrollbar = { source, modifier ->
        ListScrollbar(state, source, modifier)
    }, content = content)
}

@Composable
private fun ScrollbarOverlay(
    state: ScrollableState,
    contentPadding: PaddingValues,
    scrollbar: @Composable (MutableInteractionSource, Modifier) -> Unit,
    content: @Composable () -> Unit,
) {
    if (!LocalWindowHasMouse.current) {
        content()
        return
    }
    val end = contentPadding.calculateEndPadding(LocalLayoutDirection.current)
    val reveal = rememberScrollbarReveal(state)
    Box(modifier = Modifier.revealsScrollbar(reveal), propagateMinConstraints = true) {
        content()
        Box(modifier = Modifier.matchParentSize()) {
            scrollbar(
                reveal.interactionSource,
                Modifier
                    .scrollbarReveal(reveal)
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .padding(
                        top = contentPadding.calculateTopPadding(),
                        bottom = contentPadding.calculateBottomPadding(),
                        end = end,
                    ),
            )
        }
    }
}

/**
 * [content], a row scrolled sideways by [state], with a scrollbar along its bottom edge in a window worked with a
 * mouse, where the vertical wheel scrolls the row too (see [verticalWheelScrollsRow]). [modifier] places the row in its
 * parent and [content] is handed what it must apply to itself, as the scrollbar needs a frame around the row. The
 * scrollbar sits under the row: [ownMargin] is the room the row already leaves under what it holds. A touch window gets
 * [content] with [modifier] as it is.
 */
@Composable
internal fun HorizontalScrollbarFrame(
    state: LazyListState,
    modifier: Modifier,
    ownMargin: Dp = KatariTheme.sizes.none,
    content: @Composable (Modifier) -> Unit,
) {
    HorizontalScrollbarOverlay(state, modifier, ownMargin, scrollbar = { source, modifier ->
        RowScrollbar(state, source, modifier)
    }, content = content)
}

/** [content], a row scrolled sideways by [state], with a scrollbar as for a lazy row. */
@Composable
internal fun HorizontalScrollbarFrame(
    state: ScrollState,
    modifier: Modifier,
    ownMargin: Dp = KatariTheme.sizes.none,
    content: @Composable (Modifier) -> Unit,
) {
    HorizontalScrollbarOverlay(state, modifier, ownMargin, scrollbar = { source, modifier ->
        RowScrollbar(state, source, modifier)
    }, content = content)
}

@Composable
private fun HorizontalScrollbarOverlay(
    state: ScrollableState,
    modifier: Modifier,
    ownMargin: Dp,
    scrollbar: @Composable (MutableInteractionSource, Modifier) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    // The bars a list around the row keeps clear of are over its top and bottom, not beside the row
    CompositionLocalProvider(LocalBringIntoViewSpec provides RowBringIntoViewSpec) {
        if (!LocalWindowHasMouse.current) {
            content(modifier)
            return@CompositionLocalProvider
        }
        val reveal = rememberScrollbarReveal(state)
        Box(
            modifier = modifier.verticalWheelScrollsRow(state).revealsScrollbar(reveal),
            propagateMinConstraints = true,
        ) {
            // A row too short to scroll has no scrollbar to keep clear of
            val scrolls = state.canScrollForward || state.canScrollBackward
            // A row may leave more room of its own than the scrollbar takes
            val missingRoom = (RowScrollbarRoom - ownMargin).coerceAtLeast(0.dp)
            content(if (scrolls) Modifier.padding(bottom = missingRoom) else Modifier)
            Box(modifier = Modifier.matchParentSize()) {
                scrollbar(
                    reveal.interactionSource,
                    Modifier
                        .scrollbarReveal(reveal)
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

private object RowBringIntoViewSpec : BringIntoViewSpec

// A row's scrollbar with the gap around it
private val RowScrollbarRoom = 12.dp

/**
 * A desktop scrollbar, dragged or clicked to scroll, which reports the pointer resting on it and dragging it through
 * [interactionSource]. When it shows is [ScrollbarReveal]'s.
 */
@Composable
internal expect fun ListScrollbar(state: LazyListState, interactionSource: MutableInteractionSource, modifier: Modifier)

@Composable
internal expect fun GridScrollbar(state: LazyGridState, interactionSource: MutableInteractionSource, modifier: Modifier)

@Composable
internal expect fun RowScrollbar(state: LazyListState, interactionSource: MutableInteractionSource, modifier: Modifier)

@Composable
internal expect fun RowScrollbar(state: ScrollState, interactionSource: MutableInteractionSource, modifier: Modifier)
