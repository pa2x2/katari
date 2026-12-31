package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.dayIntensityColor
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import java.time.LocalDate
import java.time.YearMonth

/** The days of [year], a row for each month, the ones with any time lighting up stronger the more they had. */
@Composable
internal fun RecapYearDays(year: Int, durationByDay: Map<LocalDate, Long>, modifier: Modifier = Modifier) {
    val formats = rememberRecapFormats()
    val palette = LocalRecapPalette.current
    val months = remember(year) { List(MONTHS_IN_YEAR) { YearMonth.of(year, it + 1) } }
    val cells = remember(months, durationByDay, palette) {
        val busiest = durationByDay.values.maxOrNull() ?: 0L
        months.map { month ->
            List(month.lengthOfMonth()) { day ->
                durationByDay[month.atDay(day + 1)]
                    ?.let { dayIntensityColor(it, busiest, color = palette.ink, emptyColor = palette.inkFaint) }
            }
        }
    }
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
            RecapTimeCells(cells, columns = DAYS_IN_LONGEST_MONTH, rowHeight = height, rowGap = gap)
        }
    }
}

private const val MONTHS_IN_YEAR = 12
private const val DAYS_IN_LONGEST_MONTH = 31
