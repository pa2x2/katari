package app.katari.presentation.kit.button

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TwinklingIcon
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import tachiyomi.presentation.core.components.material.ButtonColors
import tachiyomi.presentation.core.components.material.TextButton
import androidx.compose.material3.ButtonDefaults as M3ButtonDefaults

/**
 * A text button with its icon above the label, for a row of equally weighted actions such as share and save.
 * [tone] colours an action by its state, such as an entry already in the library, while [ContentTone.Inherit] takes the
 * colour around it, as a viewer's tools do in its bar; [dense] fits five or more of them side by side with a smaller
 * icon and label. [twinkle] glints its icon's stars while the work it stands for runs, as [IconButton]'s does.
 */
@Composable
fun StackedActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Primary,
    dense: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    twinkle: Boolean = false,
) {
    val colors = KatariTheme.colors
    TextButton(
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        enabled = enabled,
        shape = KatariTheme.shapes.full,
        // A text button's side padding would leave a dense label too little of its share to keep a word whole
        contentPadding = if (dense) {
            PaddingValues(horizontal = KatariTheme.spacing.xs, vertical = KatariTheme.spacing.s)
        } else {
            M3ButtonDefaults.TextButtonContentPadding
        },
        colors = ButtonColors(
            containerColor = Color.Transparent,
            contentColor = tone.color(fallback = LocalContentColor.current),
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.disabledContent,
        ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val iconModifier = if (dense) Modifier.size(KatariTheme.sizes.iconSmall) else Modifier
            if (twinkle) {
                TwinklingIcon(
                    icon = icon,
                    contentDescription = null,
                    tone = ContentTone.Inherit,
                    modifier = iconModifier,
                )
            } else {
                Icon(imageVector = icon, contentDescription = null, modifier = iconModifier)
            }
            Text(text = label, role = if (dense) TextRole.Badge else null, textAlign = TextAlign.Center)
        }
    }
}
