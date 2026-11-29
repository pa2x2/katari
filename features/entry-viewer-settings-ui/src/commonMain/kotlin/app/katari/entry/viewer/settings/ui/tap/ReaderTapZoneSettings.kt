package app.katari.entry.viewer.settings.ui.tap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.viewer.chrome.ui.tap.readerTapInversionLabels
import app.katari.entry.viewer.chrome.ui.tap.readerTapZoneLabels
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.platform.presentation.platformPresentation
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic and book readers' page zones: which layout of [zones] taps turn pages in, and which of [inversionValues],
 * in the order the inversion labels name them, mirrors it, as [inversion] keeps it.
 */
@Composable
fun <T> ReaderTapZoneSettings(
    zones: ViewerSettingBinding<Int>,
    inversion: ViewerSettingBinding<T>,
    inversionValues: List<T>,
) {
    val layout by zones.state.collectAsState()
    ViewerSettingChipsRow(
        title = stringResource(platformPresentation.pageZonesLabel),
        binding = zones,
        values = readerTapZoneLabels.indices.toList(),
        label = { stringResource(readerTapZoneLabels[it]) },
    )
    if (layout.effectiveValue != DISABLED_LAYOUT) {
        ViewerSettingChipsRow(
            title = stringResource(platformPresentation.invertPageZonesLabel),
            binding = inversion,
            values = inversionValues,
            label = { stringResource(readerTapInversionLabels[inversionValues.indexOf(it)]) },
        )
    }
}

/** The layout without zones, which leaves nothing to mirror. */
private const val DISABLED_LAYOUT = 5
