package eu.kanade.presentation.more.stats.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.chartCell
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.surface.DashboardCard
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.StatisticsMetrics
import eu.kanade.presentation.more.stats.data.StatsReadingCalendar
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/**
 * Twelve months of daily time ending today, independent of the selected range. [color] is the Overview
 * primary or the selected type's accent; days before [trackingStartDate] are hatched like the chart.
 */
@Composable
internal fun StatisticsReadingCalendarCard(
    calendar: StatsReadingCalendar,
    type: EntryType?,
    color: Color,
    trackingStartDate: LocalDate?,
    formatDuration: (Long) -> String,
    onOpenDay: (LocalDate) -> Unit,
) {
    val locale = formatLocale()
    val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
    val weeks = remember(calendar.startDate, calendar.endDate, firstDayOfWeek) {
        readingCalendarWeeks(calendar.startDate, calendar.endDate, firstDayOfWeek)
    }
    val durations = remember(calendar, type) {
        weeks.flatMap { it.days }.filterNotNull().associateWith { calendar.durationOn(it, type) }
    }
    val maxDuration = durations.values.maxOrNull() ?: 0L
    val activeDays = durations.values.count { it > 0L }
    val dayFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("LLL", locale) }
    val emptyColor = KatariTheme.chart.track
    val hatchColor = KatariTheme.chart.outline
    val hatchStroke = KatariTheme.sizes.border
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollState.maxValue) { scrollState.scrollTo(scrollState.maxValue) }

    // The "Last 12 months" band above names what the calendar covers.
    DashboardCard(title = stringResource(MR.strings.statistics_reading_calendar)) {
        BoxWithConstraints {
            val cell = readingCalendarCell(maxWidth - DAY_LABEL_WIDTH - KatariTheme.spacing.s, weeks.size)
            Row {
                Column(
                    Modifier
                        .padding(top = MONTH_LABEL_HEIGHT, end = KatariTheme.spacing.s)
                        .width(DAY_LABEL_WIDTH),
                ) {
                    (0L until 7L).forEach { offset ->
                        Box(Modifier.height(cell + CELL_GAP), contentAlignment = Alignment.CenterStart) {
                            // Every other weekday keeps the column narrow while still anchoring the rows.
                            if (offset % 2L == 0L) {
                                Text(
                                    text = firstDayOfWeek.plus(offset).getDisplayName(TextStyle.SHORT, locale),
                                    role = TextRole.Badge,
                                    tone = ContentTone.Secondary,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(StatisticsTrendChartPagerIsolation)
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
                ) {
                    weeks.forEachIndexed { index, week ->
                        Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                            Box(Modifier.width(cell).height(MONTH_LABEL_HEIGHT - CELL_GAP)) {
                                week.startsMonth?.let { month ->
                                    Text(
                                        text = month.format(monthFormatter),
                                        modifier = Modifier.monthLabelWithin(
                                            (cell + CELL_GAP) * (weeks.size - index) - CELL_GAP,
                                        ),
                                        role = TextRole.Badge,
                                        tone = ContentTone.Secondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                            week.days.forEach { day ->
                                if (day == null) {
                                    Spacer(Modifier.size(cell))
                                    return@forEach
                                }
                                val duration = durations[day] ?: 0L
                                val isUntracked = trackingStartDate == null || day.isBefore(trackingStartDate)
                                val label = stringResource(
                                    MR.strings.name_value,
                                    day.format(dayFormatter),
                                    formatDuration(duration),
                                )
                                Box(
                                    Modifier
                                        .size(cell)
                                        .chartCell()
                                        .background(dayIntensityColor(duration, maxDuration, color, emptyColor))
                                        .then(
                                            if (isUntracked && duration == 0L) {
                                                Modifier.drawBehind {
                                                    drawUntrackedHatch(
                                                        0f,
                                                        size.width,
                                                        0f,
                                                        size.height,
                                                        hatchColor,
                                                        hatchStroke,
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .pressable(
                                            onClick = { onOpenDay(day) }.takeIf { duration > 0L },
                                            onClickLabel = label,
                                        )
                                        .semantics { contentDescription = label },
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = KatariTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = joinToLine(
                    pluralStringResource(MR.plurals.statistics_active_day_count, activeDays, activeDays),
                    formatDuration(durations.values.sum()),
                ),
                modifier = Modifier.weight(1f),
                role = TextRole.Supporting,
            )
            CalendarLegend(color, emptyColor)
        }
    }
}

@Composable
private fun CalendarLegend(color: Color, emptyColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        Text(
            text = stringResource(MR.strings.statistics_less),
            modifier = Modifier.padding(end = CELL_GAP),
            role = TextRole.Badge,
            tone = ContentTone.Secondary,
        )
        (0..DAY_INTENSITY_LEVELS).forEach { level ->
            Box(
                Modifier
                    .size(LEGEND_CELL_SIZE)
                    .chartCell()
                    .background(dayLevelColor(level, color, emptyColor)),
            )
        }
        Text(
            text = stringResource(MR.strings.statistics_more),
            modifier = Modifier.padding(start = CELL_GAP),
            role = TextRole.Badge,
            tone = ContentTone.Secondary,
        )
    }
}

/** Runs past its week over the next ones, [room] wide to the calendar's end, and steps back where that is too little. */
private fun Modifier.monthLabelWithin(room: Dp): Modifier = layout { measurable, constraints ->
    val label = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
    layout(constraints.maxWidth, label.height) {
        label.placeRelative((room.roundToPx() - label.width).coerceAtMost(0), 0)
    }
}

// Days grow until the weeks fill [gridWidth]; a narrower screen keeps [CELL_SIZE] and scrolls the calendar instead.
private fun readingCalendarCell(gridWidth: Dp, weeks: Int): Dp =
    ((gridWidth - CELL_GAP * (weeks - 1)) / weeks).coerceAtLeast(CELL_SIZE)

private val CELL_SIZE = StatisticsMetrics.calendarCell
private val CELL_GAP = StatisticsMetrics.calendarCellGap
private val LEGEND_CELL_SIZE = StatisticsMetrics.calendarLegendCell
private val MONTH_LABEL_HEIGHT = StatisticsMetrics.calendarMonthLabelHeight
private val DAY_LABEL_WIDTH = StatisticsMetrics.calendarDayLabelWidth
