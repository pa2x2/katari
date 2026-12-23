package app.katari.upcoming.components.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.CalendarDayCell
import eu.kanade.presentation.util.LocalCurrentDate
import kotlinx.datetime.LocalDate

@Composable
fun CalendarDay(
    date: LocalDate,
    events: Int,
    onDayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = LocalCurrentDate.current
    CalendarDayCell(
        day = date.day.toString(),
        today = date == today,
        past = date < today,
        events = events,
        onClick = onDayClick,
        modifier = modifier,
    )
}
