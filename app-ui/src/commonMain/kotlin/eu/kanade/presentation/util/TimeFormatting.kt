package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLocale
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.katari.core.platform.currentPlatformContext
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.presentation.core.util.collectAsState
import java.time.format.DateTimeFormatter

/*
 * Times of day follow the Time format setting. Its "Follow system" choice reads the system's 12/24-hour setting, which
 * can change while the app is in the background, so formats built from it are rebuilt when the app resumes.
 */

@Composable
fun rememberIs24HourSystem(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = currentPlatformContext()
    val clockFormat = LocalAppUiGraph.current.systemClockFormat
    var is24 by remember { mutableStateOf(clockFormat.is24Hour(context)) }
    DisposableEffect(lifecycleOwner.lifecycle) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                is24 = clockFormat.is24Hour(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return is24
}

/** See [UiPreferences.hourSkeleton]. */
@Composable
fun rememberHourSkeleton(): String {
    val graph = LocalAppUiGraph.current
    val timeFormat by remember { graph.uiPreferences.timeFormat }.collectAsState()
    val is24HourSystem = rememberIs24HourSystem()
    return remember(timeFormat, is24HourSystem) { UiPreferences.hourSkeleton(timeFormat, is24HourSystem) }
}

/**
 * The skeleton for a whole hour named in a sentence, such as "9 PM" or "21:00": a bare 24-hour number, as in "around
 * 21", doesn't read as a time, so it keeps its minutes.
 */
fun hourInTextSkeleton(is24Hour: Boolean): String = if (is24Hour) "Hmm" else "ha"

/** See [UiPreferences.uses24Hours]. */
@Composable
fun rememberUses24Hours(): Boolean {
    val graph = LocalAppUiGraph.current
    val locale = LocalLocale.current.platformLocale
    val timeFormat by remember { graph.uiPreferences.timeFormat }.collectAsState()
    val is24HourSystem = rememberIs24HourSystem()
    return remember(timeFormat, locale, is24HourSystem) {
        UiPreferences.uses24Hours(timeFormat, locale, is24HourSystem)
    }
}

@Composable
fun rememberTimeFormatter(): DateTimeFormatter {
    val graph = LocalAppUiGraph.current
    val locale = LocalLocale.current.platformLocale
    val timeFormat by remember { graph.uiPreferences.timeFormat }.collectAsState()
    val is24HourSystem = rememberIs24HourSystem()
    return remember(timeFormat, locale, is24HourSystem) {
        UiPreferences.timeFormat(timeFormat, locale, is24HourSystem)
    }
}

@Composable
fun rememberDateTimeFormatter(): DateTimeFormatter {
    val graph = LocalAppUiGraph.current
    val locale = LocalLocale.current.platformLocale
    val uiPreferences = remember { graph.uiPreferences }
    val dateFormat by uiPreferences.dateFormat.collectAsState()
    val timeFormat by uiPreferences.timeFormat.collectAsState()
    val is24HourSystem = rememberIs24HourSystem()
    return remember(dateFormat, timeFormat, locale, is24HourSystem) {
        UiPreferences.dateTimeFormat(dateFormat, timeFormat, locale, is24HourSystem)
    }
}
