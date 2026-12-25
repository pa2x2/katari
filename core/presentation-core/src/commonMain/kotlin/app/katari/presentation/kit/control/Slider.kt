package app.katari.presentation.kit.control

import androidx.annotation.IntRange
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import app.katari.presentation.kit.focus.controlPlace
import app.katari.presentation.kit.focus.framesRow
import app.katari.presentation.kit.focus.onlySidewaysKeys
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.theme.KatariTheme
import kotlin.math.roundToInt

/**
 * A slider over whole numbers; by default every value in [valueRange] is a step. [onMedia] draws it in the media
 * content colours without step ticks, for scrubbers laid over pages or video. A setting on a slider is a `SliderRow`.
 * A screen reader says [contentDescription], what the slider sets, and [valueDescription], its value in the words shown
 * beside it; labels that show the same are hidden from it, so the slider is one stop.
 */
@Composable
fun Slider(
    value: Int,
    onValueChange: (Int) -> Unit,
    contentDescription: String,
    valueDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: IntProgression = 0..1,
    @IntRange(from = 0) steps: Int = with(valueRange) { ((last - first) - 1).coerceAtLeast(0) },
    onValueChangeFinished: (() -> Unit)? = null,
    onMedia: Boolean = false,
    interactionSource: MutableInteractionSource = rememberControlInteractions(),
) {
    val trackRange = with(valueRange) { first.toFloat()..last.toFloat() }
    val state = remember(steps, trackRange) {
        SliderState(value = value.toFloat(), steps = steps, trackRange = trackRange)
    }
    state.value = value.toFloat()
    androidx.compose.material3.Slider(
        state = state,
        modifier = modifier
            .sliderDescription(contentDescription, valueDescription)
            .onlySidewaysKeys()
            .framesRow()
            .controlPlace(enabled),
        enabled = enabled,
        onValueChange = { onValueChange(it.roundToInt()) },
        onValueChangeFinished = onValueChangeFinished,
        colors = sliderColors(onMedia),
        interactionSource = interactionSource,
    )
}

/** A continuous slider, such as a playback position; [steps] snaps it to that many evenly spaced values in between. */
@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    contentDescription: String,
    valueDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    @IntRange(from = 0) steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    onMedia: Boolean = false,
    interactionSource: MutableInteractionSource = rememberControlInteractions(),
) {
    val state = remember(steps, valueRange) { SliderState(value = value, steps = steps, trackRange = valueRange) }
    state.value = value
    androidx.compose.material3.Slider(
        state = state,
        modifier = modifier
            .sliderDescription(contentDescription, valueDescription)
            .onlySidewaysKeys()
            .framesRow()
            .controlPlace(enabled),
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = sliderColors(onMedia),
        interactionSource = interactionSource,
    )
}

/** The continuous [Slider] laid out top to bottom, such as a page scrubber along the side of a reader. */
@Composable
fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    contentDescription: String,
    valueDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    @IntRange(from = 0) steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    onMedia: Boolean = false,
    interactionSource: MutableInteractionSource = rememberControlInteractions(),
) {
    val state = remember(steps, valueRange) { SliderState(value = value, steps = steps, trackRange = valueRange) }
    state.value = value
    androidx.compose.material3.VerticalSlider(
        state = state,
        modifier = modifier.sliderDescription(contentDescription, valueDescription).controlPlace(enabled),
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = sliderColors(onMedia),
        interactionSource = interactionSource,
    )
}

private fun Modifier.sliderDescription(name: String, value: String) = semantics {
    // Android would read a content description as a stop of its own, since the thumb is inside the slider
    text = AnnotatedString(name)
    stateDescription = value
}

@Composable
private fun sliderColors(onMedia: Boolean): SliderColors {
    if (!onMedia) return SliderDefaults.colors()
    val colors = KatariTheme.colors
    return SliderDefaults.colors(
        thumbColor = colors.onMedia,
        activeTrackColor = colors.onMedia,
        inactiveTrackColor = colors.onMediaVariant,
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
        disabledThumbColor = colors.onMediaVariant,
        disabledActiveTrackColor = colors.onMediaVariant,
        disabledInactiveTrackColor = colors.onMediaVariant,
        disabledActiveTickColor = Color.Transparent,
        disabledInactiveTickColor = Color.Transparent,
    )
}
