package app.katari.entry.viewer.chrome.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale
import app.katari.presentation.kit.list.ChapterLock
import eu.kanade.tachiyomi.source.entry.ChapterAccess
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant

/**
 * A chapter's lock at its source as it reads at [now]: "Locked", or when a scheduled one unlocks: the time, later today;
 * "Unlocks in 9 days" within a week, when dates are [relative]; or else the date in [dateFormat]. Null for a chapter
 * that can be read at [now].
 *
 * The series page passes the app's date settings; the readers and the player, which don't read them, take the locale's.
 */
@Composable
fun chapterLock(
    access: ChapterAccess,
    now: Long,
    relative: Boolean = true,
    dateFormat: DateTimeFormatter = localeFormat(FormatStyle.SHORT, time = false),
    timeFormat: DateTimeFormatter = localeFormat(FormatStyle.SHORT, time = true),
): ChapterLock? {
    if (!access.isLockedAt(now)) return null
    if (access !is ChapterAccess.Scheduled) {
        return ChapterLock(state = stringResource(MR.strings.chapter_locked), scheduled = false)
    }
    val timeZone = TimeZoneContext.System.currentTimeZone()
    val unlock = Instant.fromEpochMilliseconds(access.unlockAt).toLocalDateTime(timeZone)
    val days = Instant.fromEpochMilliseconds(now).toLocalDateTime(timeZone).date.daysUntil(unlock.date)
    val state = when {
        days == 0 -> stringResource(MR.strings.chapter_unlocks_at, timeFormat.format(unlock.toJavaLocalDateTime()))
        relative && days <= RELATIVE_DAYS -> pluralStringResource(MR.plurals.chapter_unlocks_in_days, days, days)
        else -> stringResource(MR.strings.chapter_unlocks_on, dateFormat.format(unlock.date.toJavaLocalDate()))
    }
    return ChapterLock(state = state, scheduled = true)
}

@Composable
private fun localeFormat(style: FormatStyle, time: Boolean): DateTimeFormatter {
    val locale = LocalLocale.current.platformLocale
    val format = if (time) DateTimeFormatter.ofLocalizedTime(style) else DateTimeFormatter.ofLocalizedDate(style)
    return format.withLocale(locale)
}

/** As far ahead as the app writes dates as days from now, as it does for upcoming updates. */
private const val RELATIVE_DAYS = 7
