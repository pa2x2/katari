package eu.kanade.presentation.util

import com.ibm.icu.text.DisplayContext
import com.ibm.icu.text.RelativeDateTimeFormatter
import com.ibm.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import com.ibm.icu.text.RelativeDateTimeFormatter.Direction
import com.ibm.icu.text.RelativeDateTimeFormatter.RelativeUnit
import com.ibm.icu.text.RelativeDateTimeFormatter.Style
import com.ibm.icu.util.ULocale
import java.util.Locale

internal actual fun relativeTimeWords(locale: Locale, abbreviated: Boolean): RelativeTimeWords {
    val formatter = RelativeDateTimeFormatter.getInstance(
        ULocale.forLocale(locale),
        null,
        if (abbreviated) Style.SHORT else Style.LONG,
        DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE,
    )
    return object : RelativeTimeWords {
        override fun minutes(count: Long, past: Boolean) = units(count, past, RelativeUnit.MINUTES)
        override fun hours(count: Long, past: Boolean) = units(count, past, RelativeUnit.HOURS)
        override fun days(count: Long, past: Boolean) = units(count, past, RelativeUnit.DAYS)
        override fun nextDay(past: Boolean): String = formatter.format(direction(past), AbsoluteUnit.DAY)

        private fun units(count: Long, past: Boolean, unit: RelativeUnit): String =
            formatter.format(count.toDouble(), direction(past), unit)

        private fun direction(past: Boolean) = if (past) Direction.LAST else Direction.NEXT
    }
}
