package app.katari.presentation.kit.focus

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.launch

/**
 * Frames the focused control in [content] in the accent colour while the keyboard is in use, never for a mouse or a
 * finger. Its inner line keeps the frame apart from a control filled with the accent. Every ripple draws it, inside the
 * control's edge; one on a shape of its own is given that as its `focusRingShape`. What has no ripple takes
 * [focusFrameAround], and a row group draws a frame around the whole row ([FocusFrameOnGroup]).
 */
@Composable
internal fun FocusFrame(content: @Composable () -> Unit) {
    val shown = focusFramesShown()
    val colors = KatariTheme.colors
    CompositionLocalProvider(
        LocalIndication provides ripple(focusRingShape = KatariTheme.shapes.small),
        LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingThemeConfiguration,
        // Hidden by its colour, as a frame turned on along with the key that moves focus misses that first move
        LocalRippleConfiguration provides RippleConfiguration(
            focus = RippleConfiguration.Focus.InsetRing(
                outerStrokeColor = if (shown) colors.primary else Color.Transparent,
                innerStrokeColor = if (shown) colors.surface else Color.Transparent,
            ),
        ),
        content = content,
    )
}

/** Whether what is focused is framed: while the keyboard is in use here rather than in an overlay on top. */
@Composable
internal fun focusFramesShown(): Boolean =
    LocalInputModeManager.current.inputMode == InputMode.Keyboard && LocalFocusRoot.current?.isCovered != true

/** The focus frame alone, a little outside what is focused, for text and pictures that would cover one inside them. */
@Composable
internal fun focusFrameAround(): IndicationNodeFactory =
    FocusFrameAround(KatariTheme.colors.primary, KatariTheme.sizes.selectedBorder)

private data class FocusFrameAround(val color: Color, val width: Dp) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusFrameAroundNode(interactionSource, color, width)
}

private class FocusFrameAroundNode(
    private val interactions: InteractionSource,
    private val color: Color,
    private val width: Dp,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            interactions.interactions.collect {
                when (it) {
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val byKeyboard = currentValueOf(LocalInputModeManager).inputMode == InputMode.Keyboard
        if (!focused || !byKeyboard || currentValueOf(LocalFocusRoot)?.isCovered == true) return
        val stroke = width.toPx()
        // The line's middle: its own width away from what it goes around
        val gap = stroke * 1.5f
        drawRoundRect(
            color = color,
            topLeft = Offset(-gap, -gap),
            size = Size(size.width + gap * 2, size.height + gap * 2),
            cornerRadius = CornerRadius(gap * 2),
            style = Stroke(stroke),
        )
    }
}
