package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.entryCoverScale
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.domain.library.model.CoverSize

/**
 * Entries as books on shelves, seen by their spines, such as the library's shelf display mode. Each line of books stands
 * on a board from side to side. It is a [CoverGrid] whose columns are one spine wide, so everything else in it, such as
 * a heading, spans a whole line. Books are [app.katari.presentation.kit.surface.ShelfBook]s in items whose content type
 * is [ShelfBooks], which is what puts a board under them, and are as tall as [sizing]'s size says. Covers side by side
 * go in a [CoverGrid].
 */
@Composable
fun ShelfGrid(
    sizing: CoverSizing,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    fastScroll: Boolean = false,
    content: LazyGridScope.(columnCount: Int) -> Unit,
) {
    CompositionLocalProvider(LocalBookHeight provides sizing.size.bookHeight()) {
        CoverGrid(
            columns = ShelfCells,
            modifier = modifier.boardsBehind(state),
            state = state,
            contentPadding = contentPadding,
            fastScroll = fastScroll,
            horizontalArrangement = Arrangement.spacedBy(ShelfMetrics.bookGap),
            sizing = sizing,
            content = content,
        )
    }
}

/** The content type of a [ShelfGrid]'s items that stand on a board, whether one book or a row of them. */
data object ShelfBooks

/** One spine to a column. What is left over goes to the last one, so that a heading reaches the end of the board. */
internal data object ShelfCells : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val spine = ShelfMetrics.spine.roundToPx()
        val columns = ((availableSize + spacing) / (spine + spacing)).coerceAtLeast(1)
        val used = columns * spine + (columns - 1) * spacing
        return List(columns) { if (it == columns - 1) spine + availableSize - used else spine }
    }
}

/** How tall the books around here are, which a [ShelfGrid] sets. */
internal val LocalBookHeight = staticCompositionLocalOf<Dp> { error("Books stand in a ShelfGrid") }

/**
 * Large text needs a longer spine for as much of a title. It grows by half as much as the text, so that a shelf still
 * holds more than one line of books.
 */
@Composable
private fun CoverSize.bookHeight(): Dp {
    val height = when (this) {
        CoverSize.ExtraSmall -> 104.dp
        CoverSize.Small -> 124.dp
        CoverSize.Medium -> 152.dp
        CoverSize.Large -> 200.dp
        CoverSize.ExtraLarge -> 256.dp
    }
    return height * entryCoverScale() * textGrowth()
}

@Composable
private fun textGrowth(): Float = 1f + (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f) / 2

/** Whether the books around here have room for a count and a button under a title that still reads. */
@Composable
internal fun booksHoldFootAndAction(): Boolean =
    LocalBookHeight.current >= ShelfMetrics.footAndActionHeight * textGrowth()

/**
 * Draws a board under each line of books in [state]'s grid. The room for it is a part of the books' own height
 * ([ShelfMetrics.underBooks]), so a board is there for as long as any of it is in view.
 */
@Composable
private fun Modifier.boardsBehind(state: LazyGridState): Modifier {
    val colors = KatariTheme.colors
    val hairline = KatariTheme.sizes.border
    return drawBehind {
        val layout = state.layoutInfo
        val under = ShelfMetrics.underBooks.toPx()
        val board = ShelfMetrics.board.toPx()
        layout.visibleItemsInfo
            .filter { it.contentType == ShelfBooks }
            .groupBy({ it.row }, { it.offset.y + it.size.height })
            .values
            .forEach { bottoms ->
                val top = bottoms.max() - layout.viewportStartOffset - under
                drawRect(colors.surfaceContainerHighest, Offset(0f, top), Size(size.width, board))
                drawRect(colors.outlineVariant, Offset(0f, top), Size(size.width, hairline.toPx()))
                drawRect(
                    color = colors.outlineVariant,
                    topLeft = Offset(0f, top + board - hairline.toPx()),
                    size = Size(size.width, hairline.toPx()),
                )
            }
    }
}

internal object ShelfMetrics {
    val spine = 40.dp
    val bookGap = 2.dp

    val board = 7.dp

    /** What a book leaves free below itself: the board and the gap to the next shelf. */
    val underBooks = 15.dp

    /** The shortest books that hold a count and a button and leave about half their height to the title. */
    val footAndActionHeight = 140.dp

    /** How far a picked book stands out above the others, which each book leaves free above itself. */
    val raise = 10.dp
}
