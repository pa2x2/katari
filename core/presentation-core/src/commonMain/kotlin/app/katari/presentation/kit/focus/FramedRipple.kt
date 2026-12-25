package app.katari.presentation.kit.focus

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Material's ripple, which draws the [FocusFrame] along [focusRingShape], for every control the kit gives a ripple
 * itself. A control of Material's own takes [rememberControlInteractions] instead.
 */
internal fun framedRipple(
    focusRingShape: Shape? = null,
    bounded: Boolean = true,
    radius: Dp = Dp.Unspecified,
): IndicationNodeFactory =
    FramedRipple(ripple(bounded = bounded, radius = radius, focusRingShape = focusRingShape))

/** What happens to a control of Material's own, which brings its ripple, so that its [FocusFrame] goes with focus. */
@Composable
internal fun rememberControlInteractions(): MutableInteractionSource =
    remember { ControlInteractions(MutableInteractionSource()) }

private data class FramedRipple(val ripple: IndicationNodeFactory) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        ripple.create(RippleInteractions(interactionSource))
}

private class RippleInteractions(source: InteractionSource) : InteractionSource {
    override val interactions = source.interactions.unfocusedBeforeHover()
}

private class ControlInteractions(source: MutableInteractionSource) : MutableInteractionSource by source {
    override val interactions = source.interactions.unfocusedBeforeHover()
}

/**
 * Material's ripple leaves the frame on a control that loses focus while the pointer is over it, if that came after
 * focus did, as when a list moved by keys passes under a resting pointer. So the pointer leaves for as long as it takes
 * focus to go.
 */
private fun Flow<Interaction>.unfocusedBeforeHover(): Flow<Interaction> = flow {
    var hover: HoverInteraction.Enter? = null
    collect { interaction ->
        when (interaction) {
            is HoverInteraction.Enter -> hover = interaction
            is HoverInteraction.Exit -> hover = null
        }
        val over = hover?.takeIf { interaction is FocusInteraction.Unfocus }
        if (over != null) emit(HoverInteraction.Exit(over))
        emit(interaction)
        if (over != null) emit(over)
    }
}
