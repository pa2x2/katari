package app.katari.entry.viewer.settings.ui.tap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.entry.viewer.chrome.ui.tap.readerTapInversionLabels
import app.katari.entry.viewer.chrome.ui.tap.readerTapZoneLabels
import app.katari.entry.viewer.chrome.ui.tap.readerTapZones
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingTiles
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.gesture.TapZoneLegend
import app.katari.presentation.kit.gesture.TapZonePicture
import app.katari.presentation.kit.gesture.TapZoneRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic and book readers' page zones: which layout of [zones] taps turn pages in, each drawn as it is mirrored now
 * in a viewer [vertical] or not, and which of [inversionValues], in the order the inversion labels name them, mirrors
 * it, as [inversion] keeps it.
 */
@Composable
fun <T> ReaderTapZoneSettings(
    zones: ViewerSettingBinding<Int>,
    inversion: ViewerSettingBinding<T>,
    inversionValues: List<T>,
    vertical: Boolean,
) {
    val layout by zones.state.collectAsState()
    val mirroring by inversion.state.collectAsState()
    val inversionIndex = inversionValues.indexOf(mirroring.effectiveValue)
    ViewerSettingTiles(
        title = stringResource(platformPresentation.pageZonesLabel),
        binding = zones,
        values = readerTapZoneLabels.indices.toList(),
        label = { stringResource(readerTapZoneLabels[it]) },
        picture = { TapZonePicture(readerTapZones(it, vertical, inversionIndex)) },
    )
    val roles = remember(vertical) {
        val shown = readerTapZoneLabels.indices.flatMap { mode -> readerTapZones(mode, vertical, 0).map { it.role } }
        TapZoneRole.entries.filter { it == TapZoneRole.Menu || it in shown }
    }
    TapZoneLegend(roles)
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
