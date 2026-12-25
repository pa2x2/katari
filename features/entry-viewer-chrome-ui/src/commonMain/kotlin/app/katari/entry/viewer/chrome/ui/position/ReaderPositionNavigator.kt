package app.katari.entry.viewer.chrome.ui.position

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.SkipNext
import app.katari.icons.materialsymbols.rounded.SkipPrevious
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Slider
import app.katari.presentation.kit.control.VerticalSlider
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Shared reader seek control; callers define the position units and commit policy. A horizontal one sits in a reader's
 * bottom panel, which frames it; a vertical one stands at the window's edge as a tall panel of its own.
 * One without sections, as a title that is always one chapter, passes no [onNextSection] or [onPreviousSection].
 * A screen reader says [contentDescription], what the position counts, and [describeValue] of the current one.
 * [sliderModifier] reaches the slider, such as to follow where its thumb is.
 */
@Composable
fun ReaderPositionNavigator(
    type: ReaderPageNavigatorType,
    onNextSection: (() -> Unit)?,
    nextSectionEnabled: Boolean,
    onPreviousSection: (() -> Unit)?,
    previousSectionEnabled: Boolean,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    formatValue: (Float) -> String,
    endLabel: String,
    contentDescription: String,
    describeValue: @Composable (Float) -> String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    previousSectionDescription: String,
    nextSectionDescription: String,
    modifier: Modifier = Modifier,
    showSinglePageLabel: Boolean = false,
    onPositionClick: (() -> Unit)? = null,
    hapticFeedbackEnabled: Boolean = true,
    onValueChangeCancelled: (() -> Unit)? = null,
    sliderModifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var sliderValue by remember(valueRange, steps) { mutableFloatStateOf(value.coerceIn(valueRange)) }
    val currentOnCancel by rememberUpdatedState(onValueChangeCancelled)
    val interactionSource = remember { ReaderPositionInteractionSource(onCancel = { currentOnCancel?.invoke() }) }
    val sliderDragged by interactionSource.collectIsDraggedAsState()
    LaunchedEffect(value, sliderDragged) {
        if (!sliderDragged) sliderValue = value.coerceIn(valueRange)
    }
    val onSliderValueChange: (Float) -> Unit = {
        sliderValue = it
        onValueChange(it)
    }
    val onSliderValueChangeFinished: () -> Unit = {
        val cancelled = interactionSource.consumeCancellation()
        if (!cancelled || onValueChangeCancelled == null) onValueChangeFinished(sliderValue)
    }
    LaunchedEffect(value) {
        if (sliderDragged && hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val track = PositionTrack(
        value = sliderValue,
        contentDescription = contentDescription,
        valueDescription = describeValue(sliderValue),
        valueRange = valueRange,
        steps = steps,
        onValueChange = onSliderValueChange,
        onValueChangeFinished = onSliderValueChangeFinished,
        interactionSource = interactionSource,
    )
    if (type.isHorizontal()) {
        HorizontalReaderPageNavigator(
            isRtl = type == ReaderPageNavigatorType.HORIZONTAL_RTL,
            track = track,
            onNextSection = onNextSection,
            nextSectionEnabled = nextSectionEnabled,
            onPreviousSection = onPreviousSection,
            previousSectionEnabled = previousSectionEnabled,
            currentLabel = formatValue(sliderValue),
            totalLabel = endLabel,
            showSinglePageLabel = showSinglePageLabel,
            previousSectionDescription = previousSectionDescription,
            nextSectionDescription = nextSectionDescription,
            modifier = modifier,
            onPositionClick = onPositionClick,
            sliderModifier = sliderModifier,
        )
    } else {
        VerticalReaderPageNavigator(
            track = track,
            onNextSection = onNextSection,
            nextSectionEnabled = nextSectionEnabled,
            onPreviousSection = onPreviousSection,
            previousSectionEnabled = previousSectionEnabled,
            currentLabel = formatValue(sliderValue),
            totalLabel = endLabel,
            showSinglePageLabel = showSinglePageLabel,
            previousSectionDescription = previousSectionDescription,
            nextSectionDescription = nextSectionDescription,
            modifier = modifier,
        )
    }
}

private class PositionTrack(
    val value: Float,
    val contentDescription: String,
    val valueDescription: String,
    val valueRange: ClosedFloatingPointRange<Float>,
    val steps: Int,
    val onValueChange: (Float) -> Unit,
    val onValueChangeFinished: () -> Unit,
    val interactionSource: MutableInteractionSource,
) {
    val seekable: Boolean get() = valueRange.endInclusive > valueRange.start
}

@Composable
private fun HorizontalReaderPageNavigator(
    isRtl: Boolean,
    onPositionClick: (() -> Unit)?,
    track: PositionTrack,
    onNextSection: (() -> Unit)?,
    nextSectionEnabled: Boolean,
    onPreviousSection: (() -> Unit)?,
    previousSectionEnabled: Boolean,
    currentLabel: String,
    totalLabel: String,
    showSinglePageLabel: Boolean,
    previousSectionDescription: String,
    nextSectionDescription: String,
    modifier: Modifier,
    sliderModifier: Modifier,
) {
    val positionButtonDescription = stringResource(MR.strings.book_navigation_go_to)
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionButton(
                enabled = if (isRtl) nextSectionEnabled else previousSectionEnabled,
                onClick = if (isRtl) onNextSection else onPreviousSection,
                icon = MaterialSymbols.Rounded.SkipPrevious,
                description = if (isRtl) nextSectionDescription else previousSectionDescription,
                standsForTrack = !track.seekable,
            )

            if (track.seekable) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = if (onPositionClick != null) {
                                Modifier
                                    .sizeIn(
                                        minWidth = KatariTheme.sizes.touchTarget,
                                        minHeight = KatariTheme.sizes.touchTarget,
                                    )
                                    .pressable(onClick = onPositionClick, role = Role.Button)
                                    .semantics { this.contentDescription = positionButtonDescription }
                            } else {
                                Modifier
                            },
                            // Centred in its touch target, so it doesn't leave a gap beside the section button
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(currentLabel, modifier = Modifier.saidBySlider())
                            // Reserves the widest label's width so the track does not shift as the value changes.
                            Text(totalLabel, modifier = Modifier.alpha(0f).saidBySlider())
                        }
                        Slider(
                            value = track.value,
                            onValueChange = track.onValueChange,
                            contentDescription = track.contentDescription,
                            valueDescription = track.valueDescription,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = KatariTheme.spacing.s)
                                .firstKeyLandsHere()
                                .then(sliderModifier),
                            valueRange = track.valueRange,
                            steps = track.steps,
                            onValueChangeFinished = track.onValueChangeFinished,
                            interactionSource = track.interactionSource,
                        )
                        Text(totalLabel, modifier = Modifier.saidBySlider())
                    }
                }
            } else if (showSinglePageLabel) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(currentLabel, modifier = Modifier.saidBySlider())
                    Slider(
                        value = 1f,
                        onValueChange = {},
                        contentDescription = track.contentDescription,
                        valueDescription = track.valueDescription,
                        enabled = false,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = KatariTheme.spacing.s),
                    )
                    Text(totalLabel, modifier = Modifier.saidBySlider())
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            SectionButton(
                enabled = if (isRtl) previousSectionEnabled else nextSectionEnabled,
                onClick = if (isRtl) onPreviousSection else onNextSection,
                icon = MaterialSymbols.Rounded.SkipNext,
                description = if (isRtl) previousSectionDescription else nextSectionDescription,
                standsForTrack = !track.seekable,
            )
        }
    }
}

@Composable
private fun VerticalReaderPageNavigator(
    track: PositionTrack,
    onNextSection: (() -> Unit)?,
    nextSectionEnabled: Boolean,
    onPreviousSection: (() -> Unit)?,
    previousSectionEnabled: Boolean,
    currentLabel: String,
    totalLabel: String,
    showSinglePageLabel: Boolean,
    previousSectionDescription: String,
    nextSectionDescription: String,
    modifier: Modifier,
) {
    OverlayPanel(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier.padding(vertical = KatariTheme.spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SectionButton(
                enabled = previousSectionEnabled,
                onClick = onPreviousSection,
                icon = MaterialSymbols.Rounded.SkipPrevious,
                description = previousSectionDescription,
                modifier = Modifier.rotate(90f),
                standsForTrack = !track.seekable,
            )

            if (track.seekable) {
                Text(currentLabel, modifier = Modifier.saidBySlider())
                VerticalSlider(
                    value = track.value,
                    onValueChange = track.onValueChange,
                    contentDescription = track.contentDescription,
                    valueDescription = track.valueDescription,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = KatariTheme.spacing.s)
                        .firstKeyLandsHere(),
                    valueRange = track.valueRange,
                    steps = track.steps,
                    onValueChangeFinished = track.onValueChangeFinished,
                    interactionSource = track.interactionSource,
                )
                Text(totalLabel, modifier = Modifier.saidBySlider())
            } else if (showSinglePageLabel) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("$currentLabel / $totalLabel")
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            SectionButton(
                enabled = nextSectionEnabled,
                onClick = onNextSection,
                icon = MaterialSymbols.Rounded.SkipNext,
                description = nextSectionDescription,
                modifier = Modifier.rotate(90f),
                standsForTrack = !track.seekable,
            )
        }
    }
}

private fun Modifier.saidBySlider() = clearAndSetSemantics {}

@Composable
private fun SectionButton(
    enabled: Boolean,
    onClick: (() -> Unit)?,
    icon: ImageVector,
    description: String,
    // A section of a single page has no track to move along, so the keyboard lands here instead
    standsForTrack: Boolean,
    modifier: Modifier = Modifier,
) {
    if (onClick == null) {
        // Keeps the position clear of the bar's edge
        Spacer(modifier.size(KatariTheme.spacing.m))
        return
    }
    IconButton(
        icon = icon,
        contentDescription = description,
        onClick = onClick,
        modifier = if (standsForTrack && enabled) modifier.firstKeyLandsHere() else modifier,
        enabled = enabled,
    )
}
