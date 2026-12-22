package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.LocalInRowGroup
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.list.rowGroupEdgeInset
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * [InfoTile]s sharing the width and the tallest tile's height, such as an extension's version and language. They sit in
 * one line where each has room for its longest word, and in fewer to a line otherwise. The row lines up with the row
 * group cards beside it, or with a dialog's text.
 */
@Composable
fun InfoTileRow(
    modifier: Modifier = Modifier,
    tiles: @Composable () -> Unit,
) {
    val spacing = KatariTheme.spacing.s
    Layout(
        content = tiles,
        modifier = modifier.fillMaxWidth().padding(horizontal = rowGroupEdgeInset()),
    ) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        fun share(count: Int) = (width - gap * (count - 1)) / count
        val narrowest = measurables.maxOfOrNull { it.minIntrinsicWidth(Constraints.Infinity) } ?: 0
        val toLine = (measurables.size downTo 1).firstOrNull { narrowest <= share(it) } ?: 1
        val lines = measurables.chunked(toLine).map { line ->
            val tileWidth = share(line.size)
            val height = line.maxOf { it.minIntrinsicHeight(tileWidth) }
            line.map { it.measure(Constraints(tileWidth, tileWidth, minHeight = height)) }
        }
        val heights = lines.map { line -> line.maxOf { it.height } }
        layout(width, heights.sum() + gap * (lines.size - 1).coerceAtLeast(0)) {
            var y = 0
            lines.forEachIndexed { index, line ->
                line.forEachIndexed { column, tile -> tile.placeRelative(column * (tile.width + gap), y) }
                y += heights[index] + gap
            }
        }
    }
}

/** What tapping an [InfoTile] does, which the icon after its label shows. */
enum class InfoTileAction {
    /** Explains the fact, such as what a content warning means. */
    Explain,

    /** Changes the value, such as a tracked status. */
    Edit,
}

/**
 * One fact on a tile of its own: [value] above the [label] that names it. [onClick] makes the tile do its [action].
 * Inside a row group card the tile sits one step below the card, so it stays apart from it.
 */
@Composable
fun InfoTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueTone: ContentTone = ContentTone.Inherit,
    action: InfoTileAction = InfoTileAction.Explain,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(horizontal = KatariTheme.spacing.l, vertical = KatariTheme.spacing.m)) {
            Text(
                text = value,
                role = TextRole.ItemTitle,
                tone = valueTone,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                wholeWords = true,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f, fill = false),
                    role = TextRole.Supporting,
                    tone = ContentTone.Secondary,
                    wholeWords = true,
                )
                if (onClick != null) {
                    InlineIcon(
                        imageVector = when (action) {
                            InfoTileAction.Explain -> MaterialSymbols.Rounded.Info
                            InfoTileAction.Edit -> MaterialSymbols.Rounded.Edit
                        },
                        contentDescription = null,
                        role = TextRole.Supporting,
                        tone = ContentTone.Secondary,
                    )
                }
            }
        }
    }
    val container = if (LocalInRowGroup.current) LocalRowGroupContainer.current.lowered() else SurfaceContainer.Default
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            container = container,
            shape = KatariTheme.shapes.large,
            outlined = true,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            container = container,
            shape = KatariTheme.shapes.large,
            outlined = true,
            content = content,
        )
    }
}

private fun SurfaceContainer.lowered(): SurfaceContainer = when (this) {
    SurfaceContainer.Highest -> SurfaceContainer.High
    SurfaceContainer.High -> SurfaceContainer.Default
    else -> SurfaceContainer.Low
}
