package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.image.draw.runtimeShadersSupported
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingTiles
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.content.PageBackgroundPicture
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.viewer.pageBackground
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

private val themes = mapOf(
    1 to MR.strings.black_background,
    2 to MR.strings.gray_background,
    0 to MR.strings.white_background,
    3 to MR.strings.automatic_background,
)

/**
 * The comic's Appearance tab: the background, how pages are scaled and laid out in the reading mode in use, how sharp
 * they are drawn, how they are upscaled, and the colour filters over them. With [showsImageEnhancement] it scrolls to the
 * upscaling.
 */
@Composable
internal fun ColumnScope.AppearanceSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    showsImageEnhancement: Boolean,
) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    ViewerSettingTiles(
        title = stringResource(MR.strings.background_color),
        binding = settings.readerTheme,
        values = themes.keys.toList(),
        label = { stringResource(themes.getValue(it)) },
        picture = { PageBackgroundPicture(pageBackground(it)) },
    )

    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    if (effectiveReadingMode.type == ReadingMode.ViewerType.Webtoon) {
        StripPageAppearance(screenModel)
    } else {
        PagedPageAppearance(screenModel)
    }

    if (runtimeShadersSupported) {
        RowGroupGap()
        PageSharpnessSettings(settings)
    }

    RowGroupGap()
    ImageEnhancementSettings(settings, screenModel.pageEnhancement, bringIntoView = showsImageEnhancement)

    RowGroupGap()
    ColorFilterSettings(screenModel)
}

@Composable
private fun ColumnScope.PagedPageAppearance(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    // Both are kept counting from 1
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_image_scale_type),
        binding = settings.imageScaleType,
        values = (1..MangaReaderSettings.ImageScaleType.size).toList(),
        label = { stringResource(MangaReaderSettings.ImageScaleType[it - 1]) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_zoom_start),
        binding = settings.zoomStart,
        values = (1..MangaReaderSettings.ZoomStart.size).toList(),
        label = { stringResource(MangaReaderSettings.ZoomStart[it - 1]) },
    )

    val dualPageSplitPaged by settings.dualPageSplitPaged.state.collectAsState()
    val dualPageRotateToFit by settings.dualPageRotateToFit.state.collectAsState()
    RowGroup {
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_crop_borders), settings.cropBorders) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_landscape_zoom), settings.landscapeZoom) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_dual_page_split), settings.dualPageSplitPaged) }
        if (dualPageSplitPaged.effectiveValue) {
            row {
                ViewerSettingToggleRow(stringResource(MR.strings.pref_dual_page_invert), settings.dualPageInvertPaged)
            }
        }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_page_rotate), settings.dualPageRotateToFit) }
        if (dualPageRotateToFit.effectiveValue) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_page_rotate_invert),
                    settings.dualPageRotateToFitInvert,
                )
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
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_crop_borders), settings.cropBordersWebtoon) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_dual_page_split), settings.dualPageSplitWebtoon) }
        if (dualPageSplitWebtoon.effectiveValue) {
            row {
                ViewerSettingToggleRow(stringResource(MR.strings.pref_dual_page_invert), settings.dualPageInvertWebtoon)
            }
        }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_page_rotate), settings.dualPageRotateToFitWebtoon) }
        if (dualPageRotateToFitWebtoon.effectiveValue) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_page_rotate_invert),
                    settings.dualPageRotateToFitInvertWebtoon,
                )
            }
        }
    }
}
