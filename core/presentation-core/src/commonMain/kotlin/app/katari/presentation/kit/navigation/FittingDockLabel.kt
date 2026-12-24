package app.katari.presentation.kit.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * A dock item's [label] on one line, [startGap] after the icon beside it or [topGap] under the icon above it. One too
 * long for the room, as some languages' are, is drawn a step smaller, then cut with "…". Where even that would leave
 * only a stub of it, as at the largest text sizes, it isn't shown and takes no room: the icon names the
 * destination, to accessibility services too.
 */
@Composable
internal fun FittingDockLabel(
    label: String,
    modifier: Modifier = Modifier,
    startGap: Dp = KatariTheme.sizes.none,
    topGap: Dp = KatariTheme.sizes.none,
) {
    Layout(
        content = {
            LABEL_ROLES.forEach { role ->
                Text(
                    text = label,
                    role = role,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        },
        // The item says its label itself, for when none shows
        modifier = modifier.clearAndSetSemantics {},
    ) { labels, constraints ->
        val start = startGap.roundToPx()
        val top = topGap.roundToPx()
        val room = constraints.maxWidth - start
        val widths = labels.map { it.maxIntrinsicWidth(constraints.maxHeight) }
        val fitting = widths.indexOfFirst { it <= room }
        val shown = when {
            fitting >= 0 -> labels[fitting]
            room >= widths.last() * MIN_SHOWN_SHARE -> labels.last()
            else -> null
        }?.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = room))
        layout(shown?.let { it.width + start } ?: 0, shown?.let { it.height + top } ?: 0) {
            shown?.placeRelative(start, top)
        }
    }
}

private val LABEL_ROLES = listOf(TextRole.Label, TextRole.Caption)

private const val MIN_SHOWN_SHARE = 0.8f
