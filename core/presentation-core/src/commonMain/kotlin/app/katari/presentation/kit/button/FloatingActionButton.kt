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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
 * the action works meanwhile. [progress], from 0 to 1, fills the button as far as what it opens is already done, such as
 * the chapter Resume continues; null leaves it plain.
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
    progress: Float? = null,
) {
    val shape = FloatingActionButtonDefaults.smallExtendedFabShape
    val plainContent = KatariTheme.colors.onSecondaryContainer
    val fill = rememberProgressFillColors(KatariTheme.colors.secondaryContainer, plainContent)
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
            .semantics { contentDescription = label }
            .then(if (progress != null) Modifier.progressFill(progress, fill, shape, RestingElevation) else Modifier),
        expanded = expanded,
        shape = shape,
        interactionSource = rememberControlInteractions(),
        // The fill brings the container and its shadow, as Material's own would cover it
        containerColor = if (progress != null) Color.Transparent else KatariTheme.colors.secondaryContainer,
        contentColor = if (progress != null) fill.content else plainContent,
        elevation = if (progress != null) {
            FloatingActionButtonDefaults.bottomAppBarFabElevation()
        } else {
            FloatingActionButtonDefaults.elevation()
        },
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

// Material's own for this button
private val RestingElevation = 6.dp
