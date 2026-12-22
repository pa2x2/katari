package app.katari.presentation.kit.pointer

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * Makes something a feature arranges itself react to a press, such as a day of the reading calendar or the name of the
 * chapter playing. A null [onClick] leaves it plain. A row, card or button is the kit component for it instead.
 * [onClickLabel] is what a screen reader says the press does. Without a [ripple] a press leaves no mark, for text and
 * pictures that would look like a button with one, such as an entry's title.
 */
@Composable
fun Modifier.pressable(
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClick: (() -> Unit)? = null,
    ripple: Boolean = true,
): Modifier =
    if (onClick == null) {
        this
    } else {
        clickCursor(enabled).combinedClickable(
            interactionSource = null,
            indication = if (ripple) LocalIndication.current else null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
