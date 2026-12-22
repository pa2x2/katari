package app.katari.presentation.kit.chip

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.layout.HorizontalScrollbarFrame
import app.katari.presentation.kit.navigation.fadeScrolledEdges
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Chips side by side, such as an entry's tags: on one line that scrolls sideways, fading where more are hidden, or with
 * [wrap] continued onto as many lines as they need. Chips keep their own touch margin, which also spaces wrapped lines apart.
 */
@Composable
fun ChipRow(
    wrap: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val gap = Arrangement.spacedBy(KatariTheme.spacing.s)
    if (wrap) {
        FlowRow(
            modifier = modifier.padding(horizontal = KatariTheme.spacing.contentInset),
            horizontalArrangement = gap,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    } else {
        val scrollState = rememberScrollState()
        HorizontalScrollbarFrame(scrollState, modifier, ownMargin = ChipTouchMargin) { rowModifier ->
            Row(
                modifier = rowModifier
                    .fadeScrolledEdges(scrollState, Orientation.Horizontal)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = KatariTheme.spacing.contentInset),
                horizontalArrangement = gap,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                content()
            }
        }
    }
}

// What a chip's touch target reaches past the chip
private val ChipTouchMargin = 8.dp
