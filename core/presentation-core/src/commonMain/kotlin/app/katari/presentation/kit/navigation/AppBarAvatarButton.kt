package app.katari.presentation.kit.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.feedback.Tooltip
import app.katari.presentation.kit.focus.controlPlace
import app.katari.presentation.kit.focus.rememberControlInteractions

/** An app bar button showing an [avatar] instead of an icon, such as the active profile's; it ends the actions. */
@Composable
fun AppBarAvatarButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit,
) {
    Tooltip(contentDescription) {
        androidx.compose.material3.IconButton(
            onClick = onClick,
            modifier = modifier.controlPlace(enabled = true).semantics { this.contentDescription = contentDescription },
            interactionSource = rememberControlInteractions(),
        ) {
            avatar()
        }
    }
}
