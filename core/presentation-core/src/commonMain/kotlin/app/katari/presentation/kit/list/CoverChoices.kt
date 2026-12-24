package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.layout.RowListScopeImpl
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.theme.KatariTheme

/**
 * How much a [coverChoiceItems] card says about its entry. [Brief] is a title and a line or two, so the cards stand
 * with their cover above the words, many to a line, such as the candidates for a migrated title. [Full] carries details
 * and buttons, so the cover stands beside them, two to a line, such as the possible duplicates of a title being added.
 */
enum class CoverChoiceDetail { Brief, Full }

/**
 * Entries to choose between by their cover, such as the titles a migration could move to. In a column of rows they are
 * the [CoverRow]s of one row group card. In a list whose groups wrap into columns, such as a sheet opened as a wide
 * panel, they become cards with a large cover, as many to a line as [detail] leaves room for, so the covers can be told
 * apart. [cover] draws the image filling the slot it is given, [lines] are the title and details, and [trailing] is an
 * action at the end, such as a Details button. [selected] outlines a card or fills a row; [onClick] makes it pressable.
 */
fun <T> RowListScope.coverChoiceItems(
    items: List<T>,
    key: ((T) -> Any)? = null,
    detail: CoverChoiceDetail = CoverChoiceDetail.Brief,
    selected: (T) -> Boolean = { false },
    onClick: ((T) -> Unit)? = null,
    cover: @Composable (T) -> Unit,
    trailing: (@Composable (T) -> Unit)? = null,
    lines: @Composable ColumnScope.(T) -> Unit,
) {
    val rowsWidth = (this as? RowListScopeImpl)?.rowsWidth
    if (groupColumns <= 1 || rowsWidth == null) {
        rowGroupItems(items, key = key, selected = selected) { item ->
            CoverRow(
                cover = { cover(item) },
                onClick = onClick?.let { { it(item) } },
                trailing = trailing?.let { { it(item) } },
                lines = { lines(item) },
            )
        }
        return
    }
    val minWidth = when (detail) {
        CoverChoiceDetail.Brief -> BriefCardMinWidth
        CoverChoiceDetail.Full -> FullCardMinWidth
    }
    // Full cards stand as far apart as a panel's halves, their cards' side margins between them, so two to a line split
    // the panel as its other two-part sheets do and the sheet's buttons line up under the last one
    val gap = when (detail) {
        CoverChoiceDetail.Brief -> CardGap
        CoverChoiceDetail.Full -> KatariTheme.spacing.m * 2
    }
    val perLine = ((rowsWidth + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
    val cardLines = items.chunked(perLine)
    itemsIndexed(
        items = cardLines,
        key = key?.let { { _, line -> it(line.first()) } },
    ) { index, line ->
        CardLine(
            count = line.size,
            perLine = perLine,
            gap = gap,
            modifier = Modifier
                .then(itemMotion())
                .padding(horizontal = rowGroupEdgeInset())
                .padding(bottom = if (index < cardLines.lastIndex) gap else 0.dp),
        ) { column, measuring ->
            val item = line[column]
            // The pass that only measures leaves the cover out: its slot keeps its size without loading the image
            val itemCover: @Composable (T) -> Unit = if (measuring) { _ -> } else cover
            key(key?.invoke(item) ?: column) {
                Card(
                    container = LocalRowGroupContainer.current,
                    highlighted = selected(item),
                    onClick = onClick?.let { { it(item) } },
                ) {
                    when (detail) {
                        CoverChoiceDetail.Brief -> BriefCard(item, itemCover, trailing, lines)
                        CoverChoiceDetail.Full -> FullCard(item, itemCover, trailing, lines)
                    }
                }
            }
        }
    }
}

/**
 * [count] cards side by side, [gap] apart, each a [perLine]th of the line, all as tall as the tallest. The cards are measured first
 * at their own height (`measuring`), then drawn at that line's height, so content that wraps, such as a source name and
 * its badge, is never cut off the way an intrinsic estimate can cut it.
 */
@Composable
private fun CardLine(
    count: Int,
    perLine: Int,
    gap: Dp,
    modifier: Modifier,
    card: @Composable (column: Int, measuring: Boolean) -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val gapPx = gap.roundToPx()
        val width = (constraints.maxWidth - gapPx * (perLine - 1)) / perLine
        val height = subcompose(CardLineSlot.Measure) { repeat(count) { card(it, true) } }
            .maxOfOrNull { it.measure(Constraints(minWidth = width, maxWidth = width)).height } ?: 0
        val cards = subcompose(CardLineSlot.Draw) { repeat(count) { card(it, false) } }
            .map { it.measure(Constraints.fixed(width, height)) }
        layout(constraints.maxWidth, height) {
            cards.forEachIndexed { column, placeable -> placeable.placeRelative(column * (width + gapPx), 0) }
        }
    }
}

private enum class CardLineSlot { Measure, Draw }

@Composable
private fun <T> ColumnScope.BriefCard(
    item: T,
    cover: @Composable (T) -> Unit,
    trailing: (@Composable (T) -> Unit)?,
    lines: @Composable ColumnScope.(T) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(COVER_ASPECT)) { cover(item) }
    Column(modifier = Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s)) {
        lines(item)
    }
    // Takes what a taller card on the line adds, so every card's action sits at its bottom
    Spacer(Modifier.weight(1f))
    if (trailing != null) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(end = KatariTheme.spacing.xs, bottom = KatariTheme.spacing.xs),
            contentAlignment = Alignment.CenterEnd,
        ) {
            trailing(item)
        }
    }
}

@Composable
private fun <T> FullCard(
    item: T,
    cover: @Composable (T) -> Unit,
    trailing: (@Composable (T) -> Unit)?,
    lines: @Composable ColumnScope.(T) -> Unit,
) {
    Row(
        modifier = Modifier.padding(KatariTheme.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
    ) {
        Box(modifier = Modifier.width(FullCardCoverWidth).aspectRatio(COVER_ASPECT)) { cover(item) }
        Column(modifier = Modifier.weight(1f)) { lines(item) }
        if (trailing != null) trailing(item)
    }
}

private val CardGap: Dp = 8.dp

// A cover wide enough to tell apart, with room under it for a two-line title
private val BriefCardMinWidth = 168.dp

// A large cover beside a phone row's worth of details and buttons
private val FullCardMinWidth = 480.dp
private val FullCardCoverWidth = 120.dp

private const val COVER_ASPECT = 2f / 3f
