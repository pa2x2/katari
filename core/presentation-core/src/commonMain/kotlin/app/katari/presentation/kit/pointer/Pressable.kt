package app.katari.presentation.kit.pointer

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import app.katari.presentation.kit.focus.focusFrameAround
import app.katari.presentation.kit.focus.framedRipple

/**
 * Makes something a feature arranges itself react to a press, such as a day of the reading calendar or the name of the
 * chapter playing. A null [onClick] leaves it plain. A row, card or button is the kit component for it instead.
 * [onClickLabel] is what a screen reader says the press does. Without a [ripple] a press leaves no mark, for text and
 * pictures that would look like a button with one, such as an entry's title. [shape] is what it is clipped to, which the
 * keyboard's focus frame follows. Content that reaches the edges of what is pressed, such as a line of a card inside the
 * card's own padding, is [edgeToEdge], so that frame goes around it rather than over it.
 */
@Composable
fun Modifier.pressable(
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClick: (() -> Unit)? = null,
    ripple: Boolean = true,
    shape: Shape? = null,
    edgeToEdge: Boolean = false,
): Modifier {
    if (onClick == null) return this
    val interactions = remember { MutableInteractionSource() }
    val framed = if (edgeToEdge) indication(interactions, focusFrameAround()) else this
    return framed
        .clickTarget(enabled)
        .combinedClickable(
            interactionSource = interactions,
            indication = when {
                !ripple -> focusFrameAround()
                edgeToEdge -> ripple(enableFocusIndication = false)
                shape != null -> framedRipple(focusRingShape = shape)
                else -> LocalIndication.current
            },
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}
