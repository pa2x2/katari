package eu.kanade.presentation.util

import app.katari.core.platform.PlatformContext
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.DurationUnit

fun Duration.toDurationString(context: PlatformContext, fallback: String): String {
    return toComponents { days, hours, minutes, seconds, _ ->
        buildList(4) {
            if (days != 0L) add(context.stringResource(MR.strings.day_short, days))
            if (hours != 0) add(context.stringResource(MR.strings.hour_short, hours))
            if (minutes != 0 && (days == 0L || hours == 0)) {
                add(
                    context.stringResource(MR.strings.minute_short, minutes),
                )
            }
            if (seconds != 0 && days == 0L && hours == 0) add(context.stringResource(MR.strings.seconds_short, seconds))
        }.joinToString(" ").ifBlank { fallback }
    }
}

/**
 * A countdown's time left as minutes and seconds, such as 1:41; a time already past reads 0:00. A second begun counts
 * whole, so the count changes at the very moment [rememberCurrentTime] ticks. Rounded down, it would change just after,
 * and a tick right on time would show the old count and the next one, a little late, skip the count between.
 */
fun Duration.toCountdownString(): String {
    val seconds = ceil(coerceAtLeast(Duration.ZERO).toDouble(DurationUnit.SECONDS)).toLong()
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
