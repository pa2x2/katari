package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.MangaReaderSettings.Companion.ColorFilterMode
import app.katari.entry.interactions.reader.settings.MangaReaderSettings.Companion.colorFilterBlendMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.content.PageFilterSwatch
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt

/** The brightness and colour filters drawn over the comic's pages, and its grayscale and inverted colours. */
@Composable
internal fun ColumnScope.ColorFilterSettings(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()

    val customBrightness by settings.customBrightness.state.collectAsState()
    val customBrightnessValue by settings.customBrightnessValue.state.collectAsState()
    val colorFilter by settings.colorFilter.state.collectAsState()
    val colorFilterValue by settings.colorFilterValue.state.collectAsState()
    val colorFilterMode by settings.colorFilterMode.state.collectAsState()

    RowGroup {
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_custom_brightness), settings.customBrightness) }
        /*
         * Sets the brightness of the screen. Range is [-75, 100].
         * From -75 to -1 a semi-transparent black view is shown at the top with the minimum brightness.
         * From 1 to 100 it sets that value as brightness.
         * 0 sets system brightness and hides the overlay.
         */
        if (customBrightness.effectiveValue) {
            row {
                SliderRow(
                    value = customBrightnessValue.effectiveValue,
                    valueRange = -75..100,
                    steps = 0,
                    title = stringResource(MR.strings.pref_custom_brightness),
                    onValueChange = { value -> scope.launch { settings.customBrightnessValue.updateEntry(value) } },
                    setting = settings.customBrightnessValue.definition.profilePreference,
                )
            }
        }
        row {
            ViewerSettingToggleRow(
                stringResource(MR.strings.pref_custom_color_filter),
                settings.colorFilter,
                preview = if (colorFilter.effectiveValue) {
                    {
                        PageFilterSwatch(
                            colorFilterValue.effectiveValue,
                            colorFilterBlendMode(colorFilterMode.effectiveValue),
                        )
                    }
                } else {
                    null
                },
            )
        }
        if (colorFilter.effectiveValue) {
            row {
                ColorChannelSlider(
                    title = stringResource(MR.strings.color_filter_r_value),
                    value = colorFilterValue.effectiveValue.channel(16),
                    onValueChange = { red ->
                        val newValue = getColorValue(colorFilterValue.effectiveValue, red, RED_MASK, 16)
                        scope.launch { settings.colorFilterValue.updateEntry(newValue) }
                    },
                )
            }
            row {
                ColorChannelSlider(
                    title = stringResource(MR.strings.color_filter_g_value),
                    value = colorFilterValue.effectiveValue.channel(8),
                    onValueChange = { green ->
                        val newValue = getColorValue(colorFilterValue.effectiveValue, green, GREEN_MASK, 8)
                        scope.launch { settings.colorFilterValue.updateEntry(newValue) }
                    },
                )
            }
            row {
                ColorChannelSlider(
                    title = stringResource(MR.strings.color_filter_b_value),
                    value = colorFilterValue.effectiveValue.channel(0),
                    onValueChange = { blue ->
                        val newValue = getColorValue(colorFilterValue.effectiveValue, blue, BLUE_MASK, 0)
                        scope.launch { settings.colorFilterValue.updateEntry(newValue) }
                    },
                )
            }
            row {
                val alpha = colorFilterValue.effectiveValue.channel(24)
                val strength = (alpha * 100f / 255).roundToInt()
                SliderRow(
                    title = stringResource(MR.strings.color_filter_strength),
                    value = strength,
                    valueRange = 0..100,
                    steps = 0,
                    valueText = "$strength%",
                    onValueChange = { percent ->
                        val newAlpha = (percent * 255f / 100).roundToInt()
                        val newValue = getColorValue(colorFilterValue.effectiveValue, newAlpha, ALPHA_MASK, 24)
                        scope.launch { settings.colorFilterValue.updateEntry(newValue) }
                    },
                )
            }
        }
    }

    if (colorFilter.effectiveValue) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_color_filter_mode),
            binding = settings.colorFilterMode,
            values = ColorFilterMode.indices.toList(),
            label = { stringResource(ColorFilterMode[it].first) },
        )
    } else {
        RowGroupGap()
    }

    RowGroup {
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_grayscale), settings.grayscale) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_inverted_colors), settings.invertedColors) }
    }
}

@Composable
private fun ColorChannelSlider(title: String, value: Int, onValueChange: (Int) -> Unit) {
    SliderRow(value = value, valueRange = 0..255, steps = 0, title = title, onValueChange = onValueChange)
}

/** The 8-bit channel of this ARGB colour that starts at bit [bitShift]. */
private fun Int.channel(bitShift: Int): Int = (this ushr bitShift) and 0xFF

private fun getColorValue(currentColor: Int, color: Int, mask: Long, bitShift: Int): Int {
    return (color shl bitShift) or (currentColor and mask.inv().toInt())
}
private const val ALPHA_MASK: Long = 0xFF000000
private const val RED_MASK: Long = 0x00FF0000
private const val GREEN_MASK: Long = 0x0000FF00
private const val BLUE_MASK: Long = 0x000000FF
