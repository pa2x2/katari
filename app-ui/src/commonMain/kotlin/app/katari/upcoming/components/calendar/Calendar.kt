package app.katari.upcoming.components.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.katari.entry.ui.cover.CoverStrip
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CalendarDayCell
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.upcoming.UpcomingDay
import app.katari.upcoming.UpcomingTitle
import eu.kanade.presentation.util.LocalCurrentDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toJavaDayOfWeek
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private const val DAYS_OF_WEEK = 7

@Composable
fun Calendar(
    selectedYearMonth: YearMonth,
    days: List<UpcomingDay>,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (day: LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        CalenderHeader(
            yearMonth = selectedYearMonth,
            onPreviousClick = { setSelectedYearMonth(selectedYearMonth.minusMonth()) },
            onNextClick = { setSelectedYearMonth(selectedYearMonth.plusMonth()) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = KatariTheme.spacing.s)
                .padding(start = KatariTheme.spacing.l),
        )
        CalendarGrid(
            selectedYearMonth = selectedYearMonth,
            days = days,
            onClickDay = onClickDay,
        )
    }
}

@Composable
private fun CalendarGrid(
    selectedYearMonth: YearMonth,
    days: List<UpcomingDay>,
    onClickDay: (day: LocalDate) -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val localeFirstDayOfWeek = WeekFields.of(locale).firstDayOfWeek.value
    val weekDays = remember(locale) {
        (0 until DAYS_OF_WEEK)
            .map { DayOfWeek.of((localeFirstDayOfWeek - 1 + it) % DAYS_OF_WEEK + 1) }
    }

    val cells = remember(selectedYearMonth, weekDays) {
        val before = weekDays.indexOf(selectedYearMonth.firstDay.dayOfWeek.toJavaDayOfWeek())
        List(before) { null } + selectedYearMonth.days
    }
    val titles = remember(days) { days.associate { it.date to it.titles } }

    val widest = if (currentWindowLayout().width == WindowWidth.Medium) CalendarMetrics.gridMaxWidth else Dp.Unspecified
    Column(
        modifier = Modifier.widthIn(max = widest).padding(horizontal = KatariTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        Week { index ->
            Text(
                text = weekDays[index].getDisplayName(TextStyle.NARROW, locale),
                modifier = Modifier.fillMaxWidth(),
                role = TextRole.SectionTitle,
                textAlign = TextAlign.Center,
            )
        }
        cells.chunked(DAYS_OF_WEEK).forEach { week ->
            Week { index ->
                week.getOrNull(index)?.let { date ->
                    key(date) { CalendarDay(date, titles[date].orEmpty(), onClick = { onClickDay(date) }) }
                }
            }
        }
    }
}

/** Seven equal columns, each day in the middle of the height the tallest gives them. */
@Composable
private fun Week(day: @Composable (index: Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(DAYS_OF_WEEK) { index ->
            Box(Modifier.weight(1f)) { day(index) }
        }
    }
}

@Composable
private fun CalendarDay(date: LocalDate, titles: List<UpcomingTitle>, onClick: () -> Unit) {
    val today = LocalCurrentDate.current
    CalendarDayCell(
        day = date.day.toString(),
        today = date == today,
        past = date < today,
        onClick = onClick,
        titles = titles.map(UpcomingTitle::name),
    ) { index ->
        val title = titles[index]
        CoverStrip(title.name) { modifier, onSettled ->
            EntryCover.Book(
                data = title.cover,
                title = title.name,
                modifier = modifier,
                frame = CoverFrame.None,
                onSettled = onSettled,
            )
        }
    }
}
