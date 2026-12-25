package app.katari.presentation.kit.button

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import androidx.compose.material3.SmallFloatingActionButton as MaterialSmallFloatingActionButton

/**
 * The screen's main action, floating. It collapses to its icon when not [expanded], such as while the list scrolls. It
 * animates out of and back into the screen's end corner as [visible] changes, such as when it applies only to a
 * selection. [loading] shows the wait indicator in place of [icon] while what the action opens is still being checked;
 * the action works meanwhile.
 */
@Composable
fun FloatingActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    visible: Boolean = true,
    loading: Boolean = false,
) {
    SmallExtendedFloatingActionButton(
        text = { Text(label) },
        icon = {
            if (loading) {
                LoadingIndicator(Modifier.size(KatariTheme.sizes.icon), tone = ContentTone.Inherit)
            } else {
                Icon(icon, contentDescription = null)
            }
        },
        onClick = onClick,
        // Material hides the text from accessibility services and leaves naming the button to its icon
        modifier = modifier
            .clickTarget()
            .animateFloatingActionButton(visible = visible, alignment = Alignment.BottomEnd)
            .semantics { contentDescription = label },
        expanded = expanded,
        interactionSource = rememberControlInteractions(),
        containerColor = KatariTheme.colors.secondaryContainer,
        contentColor = KatariTheme.colors.onSecondaryContainer,
    )
}

/**
 * A small icon-only floating action stacked above the screen's main one, for a secondary jump such as back to the
 * current chapter. It animates in and out like [FloatingActionButton].
 */
@Composable
fun SmallFloatingActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    MaterialSmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier.clickTarget().animateFloatingActionButton(
            visible = visible,
            alignment = Alignment.BottomEnd,
        ),
        interactionSource = rememberControlInteractions(),
        containerColor = KatariTheme.colors.secondaryContainer,
        contentColor = KatariTheme.colors.onSecondaryContainer,
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

/**
 * A floating holder beside the screen's main action for a control that draws its own states, such as a download button
 * whose ring fills while it runs. It animates in and out like [FloatingActionButton]. A plain icon action is a
 * [SmallFloatingActionButton].
 */
@Composable
fun FloatingControl(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.animateFloatingActionButton(visible = visible, alignment = Alignment.BottomEnd),
        container = SurfaceContainer.Highest,
        shape = FloatingActionButtonDefaults.smallShape,
        shadow = true,
    ) {
        Box(Modifier.size(KatariTheme.sizes.touchTarget), contentAlignment = Alignment.Center) { content() }
    }
}

/** Whether a [FloatingActionButton] over the list shows its label: while it scrolls back up, or at either end. */
fun LazyListState.shouldExpandFAB(): Boolean = lastScrolledBackward || !canScrollForward || !canScrollBackward
