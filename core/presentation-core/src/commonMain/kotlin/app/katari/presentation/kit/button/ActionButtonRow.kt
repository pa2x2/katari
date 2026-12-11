package app.katari.presentation.kit.button

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * An item's actions, such as an entry's library, updates and WebView actions, continuing on more lines where they
 * don't fit on one, so every action shows at once. Fill it with [ActionButton]s. The actions keep their own touch
 * margin, which also spaces the lines apart.
 */
@Composable
fun ActionButtonRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier.padding(horizontal = KatariTheme.spacing.contentInset),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        content()
    }
}

/**
 * One action of an [ActionButtonRow]: an outlined chip with its icon and label, shaped like the kit's other chips so
 * the actions and the tags beside them read as one set. One whose state is in effect, such as an entry already in the
 * library, colours its icon with [tone] ([ContentTone.Primary]); one that warns, such as a duplicate, colours its label
 * too ([ContentTone.Error]). A label that names a title, such as the merged entry a title is in, can be any length, so
 * the chip stops at a set width and the label ends in an ellipsis.
 */
@Composable
fun ActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Secondary,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.widthIn(max = ActionButtonMaxWidth),
        container = SurfaceContainer.None,
        shape = KatariTheme.shapes.small,
        outlined = true,
        onLongClick = onLongClick,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = AssistChipDefaults.Height)
                .padding(start = KatariTheme.spacing.s, end = KatariTheme.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(KatariTheme.sizes.iconSmall), tone = tone)
            Text(
                label,
                modifier = Modifier.weight(1f, fill = false),
                role = TextRole.Label,
                // A state in effect shows in its icon; the label stays as readable as the chips beside it.
                tone = if (tone == ContentTone.Primary) ContentTone.Inherit else tone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val ActionButtonMaxWidth = 280.dp
