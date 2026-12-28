package eu.kanade.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import app.katari.presentation.kit.list.DayDate
import eu.kanade.presentation.util.LocalCurrentDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.yearMonth
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter

/**
 * [date] beside its rows. Days of this month go by their weekday and all others by their month, as a list scrolled far
 * from today shows only the dates of the rows in view. [total] is what the day's rows add up to.
 */
@Composable
fun dayDate(date: LocalDate, total: String? = null): DayDate {
    val today = LocalCurrentDate.current
    val locale = LocalLocale.current.platformLocale
    val pattern = if (date.yearMonth == today.yearMonth) "ccc" else "LLL"
    val name = remember(date, pattern, locale) {
        DateTimeFormatter.ofPattern(pattern, locale).format(date.toJavaLocalDate())
    }
    val spokenDate = relativeDateText(date)
    return DayDate(
        number = date.day.toString(),
        name = if (date == today) stringResource(MR.strings.today) else name,
        year = date.year.takeIf { it != today.year }?.toString(),
        total = total,
        isToday = date == today,
        spoken = if (total == null) spokenDate else stringResource(MR.strings.list_pair, spokenDate, total),
    )
}
