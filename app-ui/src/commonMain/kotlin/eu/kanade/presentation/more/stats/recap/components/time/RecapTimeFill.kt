package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.HOUR_MILLIS
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.MINUTE_MILLIS
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import kotlin.math.ceil

/**
 * [durationMillis] as cells that light up in step with the page's count-up: the minutes of an hour, the hours of a day,
 * or a row of 24 hours for each day the time makes end to end.
 */
@Composable
internal fun RecapTimeFill(durationMillis: Long, modifier: Modifier = Modifier) {
    val hours = (durationMillis / HOUR_MILLIS).toInt()
    when {
        hours < 1 -> LoneRow(
            cells = MINUTES_IN_HOUR,
            filled = (durationMillis / MINUTE_MILLIS).toInt(),
            end = pluralStringResource(MR.plurals.statistics_recap_minutes, MINUTES_IN_HOUR, MINUTES_IN_HOUR),
            modifier = modifier,
        )
        hours < HOURS_IN_DAY -> LoneRow(
            cells = HOURS_IN_DAY,
            filled = hours,
            end = pluralStringResource(MR.plurals.statistics_recap_hours, HOURS_IN_DAY, HOURS_IN_DAY),
            modifier = modifier,
        )
        else -> DayRows(hours, modifier)
    }
}

@Composable
private fun LoneRow(cells: Int, filled: Int, end: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        RecapTimeCells(
            rows = listOf(cellRow(filled, cells)),
            columns = cells,
            rowHeight = StoryMetrics.timeRowLone,
            rowGap = StoryMetrics.timeRowGap,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", role = TextRole.Caption, tone = ContentTone.Secondary)
            Text(end, role = TextRole.Caption, tone = ContentTone.Secondary)
        }
    }
}

@Composable
private fun DayRows(hours: Int, modifier: Modifier) {
    val rows = ceil(hours / HOURS_IN_DAY.toFloat()).toInt()
    val gap = if (rows > LOOSE_ROWS) StoryMetrics.timeRowGapTight else StoryMetrics.timeRowGap
    BoxWithConstraints(modifier) {
        RecapTimeCells(
            rows = List(rows) { cellRow(filled = hours - it * HOURS_IN_DAY, cells = HOURS_IN_DAY) },
            columns = HOURS_IN_DAY,
            rowHeight = minOf(StoryMetrics.timeRowMax, (maxHeight - gap * (rows - 1)) / rows),
            rowGap = gap,
        )
    }
}

@Composable
private fun cellRow(filled: Int, cells: Int): List<Color?> {
    val ink = LocalRecapPalette.current.ink
    return List(cells) { cell -> ink.takeIf { cell < filled } }
}

private const val MINUTES_IN_HOUR = 60
private const val HOURS_IN_DAY = 24

/** From more days than this, their rows move closer together. */
private const val LOOSE_ROWS = 14
