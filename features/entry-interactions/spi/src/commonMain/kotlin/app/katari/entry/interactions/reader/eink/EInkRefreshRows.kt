package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.SliderRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * The rows a reader's settings show under the e-ink screen switch while it is on: how often the panel refreshes and,
 * where the device has no refresh of its own and the reader paints a flash, how the flash looks.
 */
@Composable
fun eInkRefreshRows(state: EInkRefreshState): List<@Composable () -> Unit> {
    val preferences = state.preferences
    val screen by preferences.screen.collectAsState()
    val paintsFlash = state.panel?.fullRefresh() == null
    if (!screen) return emptyList()
    val refreshRow: @Composable () -> Unit = { RefreshIntervalRow(preferences) }
    if (!paintsFlash) return listOf(refreshRow)
    return listOf<@Composable () -> Unit>(
        refreshRow,
        { FlashDurationRow(preferences) },
        { FlashColorRow(preferences) },
    )
}

@Composable
private fun RefreshIntervalRow(preferences: ReaderEInkPreferences) {
    val interval by preferences.refreshInterval.collectAsState()
    SliderRow(
        title = stringResource(MR.strings.pref_eink_refresh_interval),
        value = interval,
        valueRange = ReaderEInkPreferences.REFRESH_INTERVAL_RANGE,
        valueText = pluralStringResource(MR.plurals.pref_pages, interval, interval),
        onValueChange = preferences.refreshInterval::set,
        setting = preferences.refreshInterval,
    )
}

@Composable
private fun FlashDurationRow(preferences: ReaderEInkPreferences) {
    val millis by preferences.flashDurationMillis.collectAsState()
    SliderRow(
        title = stringResource(MR.strings.pref_flash_duration),
        value = millis / ReaderEInkPreferences.FLASH_DURATION_STEP_MILLIS,
        valueRange = ReaderEInkPreferences.FLASH_DURATION_STEPS,
        valueText = stringResource(MR.strings.pref_flash_duration_summary, millis),
        onValueChange = { steps ->
            preferences.flashDurationMillis.set(steps * ReaderEInkPreferences.FLASH_DURATION_STEP_MILLIS)
        },
        setting = preferences.flashDurationMillis,
    )
}

@Composable
private fun FlashColorRow(preferences: ReaderEInkPreferences) {
    val color by preferences.flashColor.collectAsState()
    ChipsRow(title = stringResource(MR.strings.pref_flash_with), setting = preferences.flashColor) {
        EInkFlashColor.entries.forEach { choice ->
            FilterChip(
                label = stringResource(choice.label),
                selected = choice == color,
                onClick = { preferences.flashColor.set(choice) },
            )
        }
    }
}
