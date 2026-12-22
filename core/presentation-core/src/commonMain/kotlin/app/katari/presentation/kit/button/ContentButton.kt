package app.katari.presentation.kit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A borderless button around content the other buttons cannot hold, such as an icon with a label over video, an
 * animated indicator or a two-line choice. It shows only its press feedback, rounded to a pill; size and padding belong
 * to [content]. [onLongClick] gives a long press a second action. An icon and a label side by side or stacked are an
 * [ActionButton] or a [StackedActionButton].
 */
@Composable
fun ContentButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        container = SurfaceContainer.None,
        shape = KatariTheme.shapes.full,
        enabled = enabled,
        onLongClick = onLongClick,
        content = content,
    )
}
