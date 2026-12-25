package app.katari.presentation.kit.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.ReadableLine
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Lays out a row's [leading] content, the lines of its [words] with [below] under them, and its [trailing] controls side
 * by side, centred vertically. [leadingGap] follows each leading node, [lineGap] separates the text's lines and
 * [trailingGap] precedes the controls. A slot that emits nothing is left out, with its gap.
 *
 * When the controls would squeeze a line of the words, the controls move to a line of their own under the text, still
 * at the row's end. A line is squeezed when it would break a word beside them, or, with [keepsReadableLine], wrap
 * beside them in less than a readable width, about 30 characters: a message beside a row of buttons would otherwise
 * read as a column of fragments. A list row's title and subtitle keep wrapping beside its one compact control, such as
 * a switch, however short their lines get, as lists everywhere do; held to a readable width, a settings row on a phone
 * would lose its switch under the text. Narrow windows, panels and large fonts get there; at other widths this is a
 * plain row. A line that fits beside the controls stays there however narrow, and one that can't wrap, such as a title
 * capped at one line with "…", doesn't count: it shortens instead. Neither does [below], which is arbitrary content,
 * such as a progress bar, that fills whatever width the text gets: the words' width, or with [belowUnderTrailing] the
 * room up to the row's end, under the controls, which then sit beside the words alone.
 *
 * The row fills its width, with the controls at its end, unless [fillsWidth] is false: then it is as wide as what it
 * holds, as in a pill or panel that wraps its message. [textMargin] keeps the text off the row's top and bottom where
 * it sits beside the controls, as a message beside touch-sized buttons needs once it wraps, and off the top alone where
 * the controls move under it; [stackedGap] then separates them. [textEndInset] keeps the text that far further from
 * the row's end than the controls, which sit closer because their own touch padding stands in for the rest, where
 * nothing follows it: stacked above the controls, or [below] under them. [leadingAtFirstLine] puts [leading] level with
 * the top of the words' first line rather than centred, as a notice's icon beside a message of several lines.
 * [stackedAtStart] starts the controls with the text when they move under it, for a trailing part that is text itself.
 */
@Composable
internal fun TrailingControlsLayout(
    leading: @Composable () -> Unit,
    words: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    leadingGap: Dp,
    trailingGap: Dp,
    modifier: Modifier = Modifier,
    lineGap: Dp = KatariTheme.sizes.none,
    below: @Composable () -> Unit = {},
    belowUnderTrailing: Boolean = false,
    fillsWidth: Boolean = true,
    stackedGap: Dp = KatariTheme.spacing.s,
    stackedAtStart: Boolean = false,
    textMargin: Dp = KatariTheme.sizes.none,
    textEndInset: Dp = KatariTheme.sizes.none,
    leadingAtFirstLine: Boolean = false,
    keepsReadableLine: Boolean = false,
) {
    val readableLineWidth = ReadableLine
    Layout(
        contents = listOf(leading, words, below, trailing),
        modifier = modifier,
        measurePolicy = MultiContentMeasurePolicy { (leadingSlot, wordsSlot, belowSlot, trailingSlot), constraints ->
            val leadingGapPx = leadingGap.roundToPx()
            val trailingGapPx = trailingGap.roundToPx()
            val lineGapPx = lineGap.roundToPx()
            val margin = textMargin.roundToPx()
            fun measureText(
                words: List<Measurable>,
                below: List<Measurable>,
                constraints: Constraints,
                blockMargin: Int = margin,
            ) = TextBlock((words + below).map { it.measure(constraints) }, lineGapPx, blockMargin)
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val leadingPlaceables = leadingSlot.map { it.measure(loose) }
            val textStart = leadingPlaceables.sumOf { it.width + leadingGapPx }
            val trailingMeasurable = trailingSlot.firstOrNull()

            if (!constraints.hasBoundedWidth) {
                val trailingPlaceable = trailingMeasurable?.measure(loose)
                val text = measureText(wordsSlot, belowSlot, loose)
                val trailingWidth = trailingPlaceable?.let { it.width + trailingGapPx } ?: 0
                return@MultiContentMeasurePolicy placeInline(
                    textStart + text.width + trailingWidth,
                    constraints,
                    leadingPlaceables,
                    leadingGapPx,
                    leadingAtFirstLine,
                    text,
                    trailingPlaceable,
                )
            }

            val maxWidth = constraints.maxWidth
            val textRoom = (maxWidth - textStart).coerceAtLeast(0)
            val endInset = textEndInset.roundToPx()
            val endingTextRoom = (textRoom - endInset).coerceAtLeast(0)
            val readableLine = if (keepsReadableLine) readableLineWidth.roundToPx() else 0
            val stacked = trailingMeasurable != null &&
                (textRoom - trailingGapPx - trailingMeasurable.maxIntrinsicWidth(Constraints.Infinity)).let { beside ->
                    wordsSlot.any { it.isSqueezedAt(beside, readableLine) }
                }
            fun widthFor(content: Int) = if (fillsWidth) maxWidth else content.coerceIn(constraints.minWidth, maxWidth)

            if (stacked) {
                val trailingPlaceable = trailingMeasurable.measure(loose.copy(maxWidth = textRoom))
                val text = measureText(wordsSlot, belowSlot, loose.copy(maxWidth = endingTextRoom))
                // The controls under the text keep it off the bottom, so its margin there is left out
                val textHeight = text.height - text.margin
                val topHeight = maxOf(leadingPlaceables.maxOfOrNull { it.height } ?: 0, textHeight)
                val width = widthFor(maxOf(textStart + text.width + endInset, trailingPlaceable.width))
                val height = (topHeight + stackedGap.roundToPx() + trailingPlaceable.height)
                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                layout(width, height) {
                    val textTop = (topHeight - textHeight) / 2
                    val leadingTop = text.firstLineTop(textTop, leadingAtFirstLine)
                    placeLeading(leadingPlaceables, leadingGapPx, topHeight, leadingTop)
                    text.place(this, textStart, textTop)
                    trailingPlaceable.placeRelative(
                        x = if (stackedAtStart) textStart else width - trailingPlaceable.width,
                        y = height - trailingPlaceable.height,
                    )
                }
            } else {
                val trailingPlaceable = trailingMeasurable?.measure(
                    loose.copy(maxWidth = (textRoom - trailingGapPx).coerceAtLeast(0)),
                )
                val textWidth = trailingPlaceable?.let { (textRoom - trailingGapPx - it.width).coerceAtLeast(0) }
                    ?: textRoom
                val trailingWidth = trailingPlaceable?.let { it.width + trailingGapPx } ?: 0
                if (belowUnderTrailing) {
                    val words = measureText(wordsSlot, emptyList(), loose.copy(maxWidth = textWidth))
                    val under = measureText(
                        belowSlot,
                        emptyList(),
                        loose.copy(maxWidth = endingTextRoom),
                        blockMargin = 0,
                    )
                    val width = widthFor(textStart + maxOf(words.width + trailingWidth, under.width + endInset))
                    placeOverBelow(
                        width,
                        constraints,
                        leadingPlaceables,
                        leadingGapPx,
                        leadingAtFirstLine,
                        words,
                        trailingPlaceable,
                        under,
                    )
                } else {
                    val text = measureText(wordsSlot, belowSlot, loose.copy(maxWidth = textWidth))
                    val width = widthFor(textStart + text.width + trailingWidth)
                    placeInline(
                        width,
                        constraints,
                        leadingPlaceables,
                        leadingGapPx,
                        leadingAtFirstLine,
                        text,
                        trailingPlaceable,
                    )
                }
            }
        },
    )
}

/**
 * Whether this line of text, [width] wide, would break a word or wrap into fewer than [readableLine] pixels. A line
 * that never takes more than one line however narrow it gets, such as a title capped at one line with "…", is never
 * squeezed: a line that wraps grows taller once it is narrower than it is on one line, which is how the two are told
 * apart.
 */
private fun Measurable.isSqueezedAt(width: Int, readableLine: Int): Boolean {
    val longestWord = minIntrinsicWidth(Constraints.Infinity)
    if (width >= maxOf(readableLine, longestWord)) return false
    val oneLine = maxIntrinsicWidth(Constraints.Infinity)
    return oneLine > 1 && minIntrinsicHeight(width.coerceIn(1, oneLine)) > minIntrinsicHeight(oneLine)
}

/** The words and what is below them, stacked at the text's start, [margin] off its top and bottom unless empty. */
private class TextBlock(private val lines: List<Placeable>, private val gap: Int, margin: Int) {
    val margin = if (lines.isEmpty()) 0 else margin
    val width = lines.maxOfOrNull { it.width } ?: 0
    val height = lines.sumOf { it.height } + gap * (lines.size - 1).coerceAtLeast(0) + this.margin * 2

    /** Where the first line starts with the block placed at [y], when [wanted]; null otherwise. */
    fun firstLineTop(y: Int, wanted: Boolean): Int? = if (wanted) y + margin else null

    fun place(scope: Placeable.PlacementScope, x: Int, y: Int) = with(scope) {
        var top = y + margin
        lines.forEach {
            it.placeRelative(x, top)
            top += it.height + gap
        }
    }
}

/** Places [leading] at [top], or centred in [height] where that is null. */
private fun Placeable.PlacementScope.placeLeading(leading: List<Placeable>, gap: Int, height: Int, top: Int?) {
    var x = 0
    leading.forEach {
        it.placeRelative(x, top ?: ((height - it.height) / 2))
        x += it.width + gap
    }
}

private fun MeasureScope.placeInline(
    width: Int,
    constraints: Constraints,
    leading: List<Placeable>,
    leadingGap: Int,
    leadingAtFirstLine: Boolean,
    text: TextBlock,
    trailing: Placeable?,
): MeasureResult {
    val height = maxOf(leading.maxOfOrNull { it.height } ?: 0, text.height, trailing?.height ?: 0)
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    return layout(width, height) {
        val textTop = (height - text.height) / 2
        placeLeading(leading, leadingGap, height, text.firstLineTop(textTop, leadingAtFirstLine))
        val textStart = leading.sumOf { it.width + leadingGap }
        text.place(this, textStart, textTop)
        trailing?.placeRelative(width - trailing.width, (height - trailing.height) / 2)
    }
}

/** The words with the controls beside them, and [below] under both from the text's start to the row's end. */
private fun MeasureScope.placeOverBelow(
    width: Int,
    constraints: Constraints,
    leading: List<Placeable>,
    leadingGap: Int,
    leadingAtFirstLine: Boolean,
    words: TextBlock,
    trailing: Placeable?,
    below: TextBlock,
): MeasureResult {
    val topHeight = maxOf(words.height, trailing?.height ?: 0)
    val height = maxOf(leading.maxOfOrNull { it.height } ?: 0, topHeight + below.height)
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    val top = (height - topHeight - below.height) / 2
    return layout(width, height) {
        val wordsTop = top + (topHeight - words.height) / 2
        placeLeading(leading, leadingGap, height, words.firstLineTop(wordsTop, leadingAtFirstLine))
        val textStart = leading.sumOf { it.width + leadingGap }
        words.place(this, textStart, wordsTop)
        trailing?.placeRelative(width - trailing.width, top + (topHeight - trailing.height) / 2)
        below.place(this, textStart, top + topHeight)
    }
}
