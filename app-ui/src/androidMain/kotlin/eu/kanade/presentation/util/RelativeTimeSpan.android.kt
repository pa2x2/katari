package eu.kanade.presentation.util

import android.text.format.DateUtils

internal actual fun relativeTimeSpan(epochMillis: Long, now: Long, abbreviated: Boolean): String =
    DateUtils.getRelativeTimeSpanString(
        epochMillis,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        if (abbreviated) DateUtils.FORMAT_ABBREV_ALL else 0,
    ).toString()
