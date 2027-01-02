package eu.kanade.presentation.more.settings.screen.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.reader.eink.EInkFlashColor
import app.katari.entry.interactions.reader.eink.ReaderEInkPreferences
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * The rows under the e-ink screen switch on the Readers page while it is on: how often the panel refreshes and, where
 * the device has no refresh of its own and the readers paint a flash, how the flash looks.
 */
@Composable
internal fun eInkRefreshPreferences(): List<Preference.PreferenceItem<*, *>> {
    val graph = LocalAppUiGraph.current
    val preferences = graph.readerEInkPreferences
    val screen by preferences.screen.collectAsState()
    val paintsFlash = graph.eInkPanel?.fullRefresh() == null
    val step = ReaderEInkPreferences.FLASH_DURATION_STEP_MILLIS
    return listOf(
        Preference.PreferenceItem.SliderPreference(
            preference = preferences.refreshInterval,
            title = stringResource(MR.strings.pref_eink_refresh_interval),
            valueRange = ReaderEInkPreferences.REFRESH_INTERVAL_RANGE,
            valueText = { pluralStringResource(MR.plurals.pref_pages, it, it) },
            visible = screen,
        ),
        Preference.PreferenceItem.SliderPreference(
            preference = preferences.flashDurationMillis,
            title = stringResource(MR.strings.pref_flash_duration),
            valueRange = with(ReaderEInkPreferences.FLASH_DURATION_STEPS) { first * step..last * step step step },
            valueText = { stringResource(MR.strings.pref_flash_duration_summary, it) },
            visible = screen && paintsFlash,
        ),
        Preference.PreferenceItem.ListPreference(
            preference = preferences.flashColor,
            entries = EInkFlashColor.entries.associateWith { stringResource(it.label) },
            title = stringResource(MR.strings.pref_flash_with),
            visible = screen && paintsFlash,
        ),
    )
}
