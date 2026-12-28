package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.times
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import app.katari.presentation.kit.content.chartCell
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.motion.RecapGrow
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance

/**
 * This period beside the one before as two columns. This period's starts as tall as the other and grows or shrinks to
 * [ratio] times it.
 */
@Composable
internal fun RecapComparedColumns(
    ratio: Float,
    previousLabel: String,
    currentLabel: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalRecapPalette.current
    val change by rememberRecapEntrance(CHANGE_MILLIS, CHANGE_DELAY_MILLIS, RecapGrow)
    val tallest = maxOf(1f, ratio)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(StoryMetrics.comparedColumnGap),
    ) {
        listOf(
            Triple(previousLabel, 1f, palette.inkTrack),
            Triple(currentLabel, 1f + (ratio - 1f) * change, palette.ink),
        ).forEach { (label, share, color) ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            ) {
                BoxWithConstraints(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier.weight(1f, fill = false).heightIn(max = StoryMetrics.comparedColumnMax),
                ) {
                    val height = maxOf(StoryMetrics.comparedColumnMin, share / tallest * maxHeight * OVERSHOOT_ROOM)
                    Box(Modifier.fillMaxWidth().height(height).chartCell().background(color))
                }
                StoryLetters(label, StoryLetterRole.Heading)
            }
        }
    }
}

private const val CHANGE_MILLIS = 1_100
private const val CHANGE_DELAY_MILLIS = 150

/** How much of the room the taller column takes at rest, which leaves it some to overshoot into. */
private const val OVERSHOOT_ROOM = 0.94f
