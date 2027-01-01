package eu.kanade.presentation.entry.components

import eu.kanade.tachiyomi.source.entry.EntryRating
import tachiyomi.i18n.locale.formatLocale
import java.text.NumberFormat

/** The score out of 10 with one decimal, such as 9.2. */
internal fun EntryRating.outOfTen(): String = NumberFormat.getNumberInstance(formatLocale())
    .apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    .format(score / SCORE_PER_POINT)

private const val SCORE_PER_POINT = 10.0
