package eu.kanade.presentation.util

import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.icu.text.RelativeDateTimeFormatter.Style
import android.icu.util.ULocale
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
