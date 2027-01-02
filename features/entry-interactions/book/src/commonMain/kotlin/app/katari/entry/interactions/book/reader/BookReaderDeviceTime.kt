package app.katari.entry.interactions.book.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.time.SystemClockFormat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.TimeFormat
import kotlinx.coroutines.delay
import tachiyomi.i18n.locale.formatLocale
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * The time as the device's own clock shows it, in [clockFormat], updated as each minute starts. Read anew when the
 * reader shows again, since a delay doesn't count the time a device sleeps.
 */
@Composable
internal fun rememberDeviceTime(clockFormat: SystemClockFormat): State<String> {
    val context = currentPlatformContext()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val time = remember(clockFormat, context) { mutableStateOf(clockFormat.show(LocalTime.now(), context)) }
    LaunchedEffect(lifecycle, time) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = LocalTime.now()
                time.value = clockFormat.show(now, context)
                delay(now.until(now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1), ChronoUnit.MILLIS) + 1)
            }
        }
    }
    return time
}

private fun SystemClockFormat.show(time: LocalTime, context: PlatformContext): String =
    time.format(UiPreferences.timeFormat(TimeFormat.FOLLOW_SYSTEM, formatLocale(), is24Hour(context)))
