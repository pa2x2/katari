package eu.kanade.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import app.katari.core.platform.currentPlatformContext
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.util.LocalCurrentDate
import eu.kanade.tachiyomi.util.lang.toRelativeString
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toLocalDateTime
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

@Composable
fun relativeDateText(
    dateEpochMillis: Long,
): String {
    return relativeDateText(
        localDate = Instant.fromEpochMilliseconds(dateEpochMillis)
            .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
            .date
            .takeIf { dateEpochMillis != 0L },
    )
}

/** [localDate] in the date format the user picked, also where dates are shown relative to today. */
@Composable
fun absoluteDateText(localDate: LocalDate): String {
    val locale = LocalLocale.current.platformLocale
    val graph = LocalAppUiGraph.current
    val dateFormat = remember(locale) { UiPreferences.dateFormat(graph.uiPreferences.dateFormat.get(), locale) }
    return dateFormat.format(localDate.toJavaLocalDate())
}

@Composable
fun relativeDateText(
    localDate: LocalDate?,
): String {
    val context = currentPlatformContext()
    val locale = LocalLocale.current.platformLocale

    val graph = LocalAppUiGraph.current
    val preferences = remember { graph.uiPreferences }
    val relativeTime = remember { preferences.relativeTime.get() }
    val dateFormat = remember(locale) { UiPreferences.dateFormat(preferences.dateFormat.get(), locale) }

    return localDate?.toRelativeString(
        context = context,
        today = LocalCurrentDate.current,
        relative = relativeTime,
        dateFormat = dateFormat,
    )
        ?: stringResource(MR.strings.not_applicable)
}

@Composable
fun relativeDateText(
    localDate: java.time.LocalDate?,
): String = relativeDateText(localDate?.toKotlinLocalDate())
