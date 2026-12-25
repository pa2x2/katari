package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.OnContainerFill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/** The menu of values under a field, as wide as the field and drawn as every other menu is. */
@Composable
internal fun ExposedDropdownMenuBoxScope.FieldMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.exposedDropdownSize(matchAnchorWidth = true),
        shape = KatariTheme.shapes.medium,
        containerColor = KatariTheme.colors.surfaceContainerHigh,
    ) {
        OnContainerFill(SurfaceContainer.High) { content() }
    }
}
