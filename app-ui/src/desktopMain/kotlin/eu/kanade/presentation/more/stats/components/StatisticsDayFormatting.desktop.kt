package eu.kanade.presentation.more.stats.components

import com.ibm.icu.text.DateIntervalFormat
import com.ibm.icu.util.DateInterval
import java.util.Locale

internal actual fun formatDateInterval(skeleton: String, locale: Locale, startMillis: Long, endMillis: Long): String =
    DateIntervalFormat.getInstance(skeleton, locale).format(DateInterval(startMillis, endMillis))
