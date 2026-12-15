package eu.kanade.presentation.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.image.draw.ImageScaling
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SliderRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The series' scaling filter and sharpening, which the caller shows only where runtime shaders run. */
@Composable
internal fun PageSharpnessSettings(settings: MangaReaderSettingsBindings) {
    val scope = rememberCoroutineScope()
    val sharpening by settings.imageSharpening.state.collectAsState()
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_image_scaling_filter),
        binding = settings.imageScaling,
        values = ImageScaling.entries,
        label = { stringResource(it.titleRes) },
    )
    RowGroup {
        row {
            SliderRow(
                title = stringResource(MR.strings.pref_image_sharpening),
                value = sharpening.effectiveValue,
                valueRange = PictureEnhancementSettings.SHARPENING_STEPS,
                steps = PictureEnhancementSettings.SHARPENING_STEPS.count() - 2,
                valueText = if (sharpening.effectiveValue == 0) {
                    stringResource(MR.strings.off)
                } else {
                    stringResource(MR.strings.percent, sharpening.effectiveValue)
                },
                onValueChange = { value -> scope.launch { settings.imageSharpening.updateEntry(value) } },
                setting = settings.imageSharpening.definition.profilePreference,
            )
        }
    }
}
