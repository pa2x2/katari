package app.katari.presentation.kit.control

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.pointer.clickCursor
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * One choice of a setting shown as a picture of it, such as a schematic of a layout, beside the setting's other
 * choices. [onLongClick] offers more for the choice, such as editing it. A picture over its name is a
 * [PictureChoiceTile].
 */
@Composable
fun ChoiceTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = KatariTheme.colors
    val sizes = KatariTheme.sizes
    val shape = KatariTheme.shapes.medium
    Surface(
        modifier = modifier
            // The highlight of the press and hover below is drawn outside the surface's own clip
            .clip(shape)
            .clickCursor()
            .then(
                if (onLongClick == null) {
                    Modifier.selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                } else {
                    Modifier
                        .semantics { this.selected = selected }
                        .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.RadioButton)
                },
            )
            .border(
                width = if (selected) sizes.selectedBorder else sizes.border,
                color = if (selected) colors.primary else colors.outlineVariant,
                shape = shape,
            ),
        container = if (selected) SurfaceContainer.Selected else SurfaceContainer.Default,
        shape = shape,
    ) {
        Column(content = content)
    }
}
