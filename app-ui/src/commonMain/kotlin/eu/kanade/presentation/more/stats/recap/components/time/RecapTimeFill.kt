package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.HOUR_MILLIS
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.MINUTE_MILLIS
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapCount
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import java.time.YearMonth
import kotlin.math.ceil

/**
 * [durationMillis] as cells that light up in step with the page's count-up: the minutes of an hour, the hours of a day,
 * or a row of 24 hours for each day the time makes end to end.
 *
 * @param year a recapped year, whose days are filled instead when the time makes more than two weeks; null in a month.
 */
@Composable
internal fun RecapTimeFill(durationMillis: Long, year: Int?, modifier: Modifier = Modifier) {
    val hours = (durationMillis / HOUR_MILLIS).toInt()
    val days = hours / HOURS_IN_DAY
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
        days >= DAYS_AS_ROWS && year != null -> YearRows(days, year, modifier)
        else -> DayRows(hours, modifier)
    }
}

@Composable
private fun LoneRow(cells: Int, filled: Int, end: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        TimeCells(
            listOf(filled),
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
    val gap = if (rows > DAYS_AS_ROWS) StoryMetrics.timeRowGapTight else StoryMetrics.timeRowGap
    BoxWithConstraints(modifier) {
        TimeCells(
            filled = List(rows) { (hours - it * HOURS_IN_DAY).coerceAtMost(HOURS_IN_DAY) },
            columns = HOURS_IN_DAY,
            rowHeight = minOf(StoryMetrics.timeRowMax, (maxHeight - gap * (rows - 1)) / rows),
            rowGap = gap,
        )
    }
}

/** The days of [year], a row for each month, with as many filled from its first as the time makes. */
@Composable
private fun YearRows(days: Int, year: Int, modifier: Modifier) {
    val formats = rememberRecapFormats()
    val months = List(MONTHS_IN_YEAR) { YearMonth.of(year, it + 1) }
    var left = days
    val filled = months.map { month -> left.coerceIn(0, month.lengthOfMonth()).also { left -= it } }
    BoxWithConstraints(modifier) {
        val gap = StoryMetrics.timeRowGapYear
        val height = minOf(StoryMetrics.timeRowYear, (maxHeight - gap * (MONTHS_IN_YEAR - 1)) / MONTHS_IN_YEAR)
        Row {
            Column(Modifier.width(StoryMetrics.timeMonthLabel), verticalArrangement = Arrangement.spacedBy(gap)) {
                months.forEach { month ->
                    Row(Modifier.height(height), verticalAlignment = Alignment.CenterVertically) {
                        Text(formats.narrowMonth(month), role = TextRole.Badge, tone = ContentTone.Secondary)
                    }
                }
            }
            TimeCells(filled, columns = DAYS_IN_LONGEST_MONTH, height, gap, lengths = months.map { it.lengthOfMonth() })
        }
    }
}

/**
 * Rows of cells, filled one after another.
 *
 * @param filled how many cells of each row end up filled.
 * @param lengths how many cells each row has, when not all [columns].
 */
@Composable
private fun TimeCells(
    filled: List<Int>,
    columns: Int,
    rowHeight: Dp,
    rowGap: Dp,
    lengths: List<Int>? = null,
    count: State<Float> = rememberRecapCount(),
) {
    val palette = LocalRecapPalette.current
    Canvas(Modifier.fillMaxWidth().height(rowHeight * filled.size + rowGap * (filled.size - 1))) {
        val gap = StoryMetrics.timeCellGap.toPx()
        val cell = Size((size.width - gap * (columns - 1)) / columns, rowHeight.toPx())
        val corner = CornerRadius(StoryMetrics.timeCellCorner.toPx())
        val lit = count.value * filled.sum()
        var before = 0
        filled.forEachIndexed { row, inRow ->
            repeat(lengths?.get(row) ?: columns) { column ->
                val on = column < inRow && before + column < lit
                drawRoundRect(
                    color = if (on) palette.ink else palette.inkFaint,
                    topLeft = Offset(column * (cell.width + gap), row * (rowHeight + rowGap).toPx()),
                    size = cell,
                    cornerRadius = corner,
                )
            }
            before += inRow
        }
    }
}

private const val MINUTES_IN_HOUR = 60
private const val HOURS_IN_DAY = 24
private const val MONTHS_IN_YEAR = 12
private const val DAYS_IN_LONGEST_MONTH = 31

/** The most days shown as rows of their hours where a year can be filled instead. */
private const val DAYS_AS_ROWS = 14
