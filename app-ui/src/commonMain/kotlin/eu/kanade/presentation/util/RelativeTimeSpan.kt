package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** How long ago or how soon [epochMillis] is, kept up to date while it shows; "Never" for a time that isn't set. */
@Composable
fun relativeTimeSpanString(epochMillis: Long, abbreviated: Boolean = false): String {
    if (epochMillis <= 0L) return stringResource(MR.strings.relative_time_span_never)
    val now = rememberCurrentTime(every = 1.minutes, since = Instant.fromEpochMilliseconds(epochMillis))
        .toEpochMilliseconds()
    return when {
        // Both ways: next runs are in the future, and a time recorded before the clock was set back is too.
        abs(now - epochMillis) < 1.minutes.inWholeMilliseconds -> stringResource(
            MR.strings.updates_last_update_info_just_now,
        )
        else -> relativeTimeSpan(epochMillis, now, abbreviated)
    }
}

/**
 * [epochMillis] relative to [now] in whole minutes, hours or days, such as "5 minutes ago", "in 3 hours" or
 * "yesterday", and as its date once it is a week or more away. [abbreviated] shortens the units ("5 min. ago") for a
 * label beside other content.
 */
internal expect fun relativeTimeSpan(epochMillis: Long, now: Long, abbreviated: Boolean): String
