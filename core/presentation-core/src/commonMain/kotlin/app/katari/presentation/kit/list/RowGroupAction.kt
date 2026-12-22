package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Another way on, set between row group cards as a text button lined up with their edge, such as typing a code instead
 * of scanning it, or opening in a browser the page a [RowGroupNote] above it explains. [menu] holds the `DropdownMenu`
 * the button opens, if any, such as Keep all mine's choices, so it opens at the button rather than at the cards' edge.
 * Use it instead of a button padded to the cards by hand.
 */
@Composable
fun RowGroupAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    menu: @Composable () -> Unit = {},
) {
    Box(modifier.padding(horizontal = KatariTheme.spacing.m)) {
        Box {
            Button(label = label, onClick = onClick, style = ButtonStyle.Text, icon = icon)
            menu()
        }
    }
}
