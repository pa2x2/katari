package app.katari.presentation.kit.focus

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import kotlinx.coroutines.launch

/**
 * Whether what is focused in a row of a row group is the row itself, or a slider or field it is there for. The group
 * frames the whole row then, while a button, chip or link in the row frames itself alone.
 */
internal class RowFocus {
    var focused by mutableStateOf(false)
}

/** Leaves the frame of the row in [content] to the row group around it, which reads it from [row]. */
@Composable
internal fun FocusFrameOnGroup(row: RowFocus, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalIndication provides RowIndication(ripple(enableFocusIndication = false), row),
        LocalRowFocus provides row,
        content = content,
    )
}

/** Frames the row around the slider or field after this while that is focused. */
@Composable
internal fun Modifier.framesRow(): Modifier {
    val row = LocalRowFocus.current ?: return this
    return onFocusChanged { row.focused = it.hasFocus }
}

/** The ripple of a row, which also tells [row] that the row is focused. */
private data class RowIndication(val ripple: IndicationNodeFactory, val row: RowFocus) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        RowIndicationNode(ripple.create(interactionSource), interactionSource, row)
}

private class RowIndicationNode(
    ripple: DelegatableNode,
    private val interactions: InteractionSource,
    private val row: RowFocus,
) : DelegatingNode() {
    private var focused = false

    init {
        delegate(ripple)
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactions.interactions.collect {
                when (it) {
                    is FocusInteraction.Focus -> onFocus(true)
                    is FocusInteraction.Unfocus -> onFocus(false)
                }
            }
        }
    }

    override fun onDetach() {
        if (focused) onFocus(false)
    }

    private fun onFocus(focused: Boolean) {
        this.focused = focused
        row.focused = focused
    }
}

internal val LocalRowFocus = staticCompositionLocalOf<RowFocus?> { null }
