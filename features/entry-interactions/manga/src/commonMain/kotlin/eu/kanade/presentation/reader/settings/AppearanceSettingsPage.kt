package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

private val themes = listOf(
    MR.strings.black_background to 1,
    MR.strings.gray_background to 2,
    MR.strings.white_background to 0,
    MR.strings.automatic_background to 3,
)

/**
 * The comic's Appearance tab: the background, how pages are scaled and laid out in the reading mode in use, and the
 * colour filters over them.
 */
@Composable
internal fun ColumnScope.AppearanceSettingsPage(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val readerTheme by settings.readerTheme.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_reader_theme),
        setting = settings.readerTheme.definition.profilePreference,
    ) {
        themes.forEach { (labelRes, value) ->
            FilterChip(
                selected = readerTheme.effectiveValue == value,
                onClick = { scope.launch { settings.readerTheme.updateEntry(value) } },
                label = stringResource(labelRes),
            )
        }
    }

    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    if (effectiveReadingMode.type == ReadingMode.ViewerType.Webtoon) {
        StripPageAppearance(screenModel)
    } else {
        PagedPageAppearance(screenModel)
    }

    RowGroupGap()
    ColorFilterSettings(screenModel)
}

@Composable
private fun ColumnScope.PagedPageAppearance(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val imageScaleType by settings.imageScaleType.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_image_scale_type),
        setting = settings.imageScaleType.definition.profilePreference,
    ) {
        MangaReaderSettings.ImageScaleType.mapIndexed { index, it ->
            FilterChip(
                selected = imageScaleType.effectiveValue == index + 1,
                onClick = { scope.launch { settings.imageScaleType.updateEntry(index + 1) } },
                label = stringResource(it),
            )
        }
    }

    val zoomStart by settings.zoomStart.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_zoom_start),
        setting = settings.zoomStart.definition.profilePreference,
    ) {
        MangaReaderSettings.ZoomStart.mapIndexed { index, it ->
            FilterChip(
                selected = zoomStart.effectiveValue == index + 1,
                onClick = { scope.launch { settings.zoomStart.updateEntry(index + 1) } },
                label = stringResource(it),
            )
        }
    }

    val dualPageSplitPaged by settings.dualPageSplitPaged.state.collectAsState()
    val dualPageRotateToFit by settings.dualPageRotateToFit.state.collectAsState()
    RowGroup {
        row { BindingToggleRow(stringResource(MR.strings.pref_crop_borders), settings.cropBorders) }
        row { BindingToggleRow(stringResource(MR.strings.pref_landscape_zoom), settings.landscapeZoom) }
        row { BindingToggleRow(stringResource(MR.strings.pref_dual_page_split), settings.dualPageSplitPaged) }
        if (dualPageSplitPaged.effectiveValue) {
            row { BindingToggleRow(stringResource(MR.strings.pref_dual_page_invert), settings.dualPageInvertPaged) }
        }
        row { BindingToggleRow(stringResource(MR.strings.pref_page_rotate), settings.dualPageRotateToFit) }
        if (dualPageRotateToFit.effectiveValue) {
            row {
                BindingToggleRow(stringResource(MR.strings.pref_page_rotate_invert), settings.dualPageRotateToFitInvert)
            }
        }
    }
}

@Composable
private fun ColumnScope.StripPageAppearance(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val numberFormat = remember { NumberFormat.getPercentInstance() }
    val webtoonSidePadding by settings.webtoonSidePadding.state.collectAsState()
    val dualPageSplitWebtoon by settings.dualPageSplitWebtoon.state.collectAsState()
    val dualPageRotateToFitWebtoon by settings.dualPageRotateToFitWebtoon.state.collectAsState()
    RowGroup {
        row {
            SliderRow(
                value = webtoonSidePadding.effectiveValue,
                valueRange = MangaReaderSettings.WEBTOON_PADDING_MIN..MangaReaderSettings.WEBTOON_PADDING_MAX,
                title = stringResource(MR.strings.pref_webtoon_side_padding),
                valueText = numberFormat.format(webtoonSidePadding.effectiveValue / 100f),
                onValueChange = { value -> scope.launch { settings.webtoonSidePadding.updateEntry(value) } },
                setting = settings.webtoonSidePadding.definition.profilePreference,
            )
        }
        row { BindingToggleRow(stringResource(MR.strings.pref_crop_borders), settings.cropBordersWebtoon) }
        row { BindingToggleRow(stringResource(MR.strings.pref_dual_page_split), settings.dualPageSplitWebtoon) }
        if (dualPageSplitWebtoon.effectiveValue) {
            row { BindingToggleRow(stringResource(MR.strings.pref_dual_page_invert), settings.dualPageInvertWebtoon) }
        }
        row { BindingToggleRow(stringResource(MR.strings.pref_page_rotate), settings.dualPageRotateToFitWebtoon) }
        if (dualPageRotateToFitWebtoon.effectiveValue) {
            row {
                BindingToggleRow(
                    stringResource(MR.strings.pref_page_rotate_invert),
                    settings.dualPageRotateToFitInvertWebtoon,
                )
            }
        }
    }
}
