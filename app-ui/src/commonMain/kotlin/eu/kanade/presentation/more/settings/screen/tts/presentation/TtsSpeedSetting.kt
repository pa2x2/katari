package eu.kanade.presentation.more.settings.screen.tts.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.control.StepperInput
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.list.StepperRow
import app.katari.tts.api.provider.TtsParameterRange
import eu.kanade.presentation.more.settings.widget.preferenceHighlight
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How fast the voice speaks, set as the video player's speed is. The row offers the speeds the engine can do out of
 * [SPEECH_SPEEDS], and shows one from elsewhere, such as another device, as the nearest of those.
 */
@Composable
internal fun TtsSpeedSetting(
    value: Float,
    range: TtsParameterRange,
    setting: Preference<Float>,
    onChange: (Float) -> Unit,
) {
    val slowest = maxOf(PlaybackSpeed.of(range.minimum).hundredths, SPEECH_SPEEDS.first)
    val fastest = minOf(PlaybackSpeed.of(range.maximum).hundredths, SPEECH_SPEEDS.last)
    val offered = slowest..fastest
    val speed = PlaybackSpeed(PlaybackSpeed.of(value).hundredths.coerceIn(offered))
    StepperRow(
        title = stringResource(MR.strings.tts_settings_speed),
        setting = setting,
        value = speed.hundredths,
        valueRange = offered,
        step = PlaybackSpeed.STEP,
        kind = StepperKind.Amount,
        valueFormatter = { PlaybackSpeed(it).label },
        inputSuffix = "x",
        decreaseContentDescription = stringResource(MR.strings.speed_slower),
        increaseContentDescription = stringResource(MR.strings.speed_faster),
        editContentDescription = stringResource(MR.strings.speed_enter),
        onValueChange = { onChange(PlaybackSpeed(it).multiplier) },
        modifier = Modifier.preferenceHighlight(),
        input = SpeedInput,
        presets = {
            PlaybackSpeed.PRESETS.filter { it.hundredths in offered }.forEach { preset ->
                FilterChip(
                    label = preset.label,
                    selected = preset == speed,
                    onClick = { onChange(preset.multiplier) },
                )
            }
        },
    )
}

// From 0.25x to 3x. Android's own scale starts at 0.1x, too slow to follow
private val SPEECH_SPEEDS = 25..300

private val SpeedInput = StepperInput(
    text = { PlaybackSpeed(it).number },
    parse = { PlaybackSpeed.parse(it)?.hundredths },
    decimal = true,
)
