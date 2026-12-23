package eu.kanade.presentation.more.settings.screen.tts.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.list.ControlRow
import app.katari.tts.api.provider.TtsParameterRange
import eu.kanade.presentation.more.settings.widget.preferenceHighlight
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

/** Pitch as three steps around the engine's default, which is all most voices can tell apart. */
@Composable
internal fun TtsPitchSetting(
    value: Float,
    range: TtsParameterRange,
    setting: Preference<Float>,
    onChange: (Float) -> Unit,
) {
    val options = pitchOptions(range)
    val selected = options.nearest(value)

    ControlRow(
        modifier = Modifier.preferenceHighlight(),
        title = stringResource(MR.strings.tts_settings_pitch),
        setting = setting,
    ) {
        SegmentedButtons(
            options = options,
            selected = selected,
            onSelect = { onChange(it.value) },
            label = { it.label },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The three pitch steps around [range]'s default, as far apart as the range lets them be. */
@Composable
internal fun pitchOptions(range: TtsParameterRange): List<PitchOption> = listOf(
    PitchOption(
        stringResource(MR.strings.tts_settings_pitch_low),
        (range.default * 0.8f).coerceAtLeast(range.minimum),
    ),
    PitchOption(stringResource(MR.strings.tts_settings_pitch_natural), range.default),
    PitchOption(
        stringResource(MR.strings.tts_settings_pitch_high),
        (range.default * 1.2f).coerceAtMost(range.maximum),
    ),
).distinctBy(PitchOption::value)

/** The step a pitch of [value] shows as: the nearest one. */
internal fun List<PitchOption>.nearest(value: Float): PitchOption = minBy { abs(it.value - value) }

internal data class PitchOption(
    val label: String,
    val value: Float,
)
