package app.katari.presentation.kit.pointer

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * Makes something a feature arranges itself react to a press, such as a day of the reading calendar or the name of the
 * chapter playing. A null [onClick] leaves it plain. A row, card or button is the kit component for it instead.
 * [onClickLabel] is what a screen reader says the press does.
 */
@Composable
fun Modifier.pressable(
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
): Modifier =
    if (onClick == null) {
        this
    } else {
        clickCursor(enabled).clickable(enabled = enabled, onClickLabel = onClickLabel, role = role, onClick = onClick)
    }
