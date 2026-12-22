package app.katari.presentation.kit.content

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import app.katari.presentation.kit.pointer.clickCursor
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/** Text that opens what it names, such as the store an extension comes from. Without [onClick] it reads as plain text. */
@Composable
fun LinkText(
    text: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Label,
) {
    Text(
        text = text,
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(KatariTheme.shapes.small)
                        .clickCursor()
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = KatariTheme.spacing.xxs),
        role = role,
        tone = if (onClick != null) ContentTone.Primary else ContentTone.Inherit,
        maxLines = 1,
    )
}
