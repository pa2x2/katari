package app.katari.presentation.kit.sheet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.dialog.LIGHT_DIM_FRACTION
import app.katari.presentation.kit.dialog.onOutsideTap
import app.katari.presentation.kit.focus.FocusRootScope
import app.katari.presentation.kit.shortcut.ShortcutLayerScope
import app.katari.presentation.kit.surface.SidePanel
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A modal side panel docked to the end of a reader or player, drawn in the viewer's own window so the system bars stay
 * hidden. Tapping beside it dismisses it, and [backdrop] says whether the viewer behind is shaded meanwhile. Its content
 * is disposed while hidden.
 */
@Composable
fun OverlayDrawer(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    drawerModifier: Modifier = Modifier,
    backdrop: SheetBackdrop = SheetBackdrop.Dimmed,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverlayDrawer(visible, onDismissRequest, modifier, drawerModifier, backdrop, panelFitting = null, content = content)
}

/** An [OverlayDrawer] whose panel grows to [panelFitting], as a [SidePanel] given `fitting` does. */
@Composable
internal fun OverlayDrawer(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    drawerModifier: Modifier,
    backdrop: SheetBackdrop,
    panelFitting: Dp?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KatariTheme.spacing
    val motion = KatariTheme.motion
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.matchParentSize(),
            enter = fadeIn(motion.fade()),
            exit = fadeOut(motion.fade()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        when (backdrop) {
                            SheetBackdrop.Dimmed -> Modifier.background(SurfaceContainer.Scrim)
                            SheetBackdrop.Light ->
                                Modifier
                                    .graphicsLayer { alpha = LIGHT_DIM_FRACTION }
                                    .background(SurfaceContainer.Scrim)
                            SheetBackdrop.Clear -> Modifier
                        },
                    )
                    .onOutsideTap(onDismissRequest),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                // The drawer's insets, the keyboard among them, are taken from the window's edges first: a share of
                // the whole window taken before them would count the window's bottom edge again above the keyboard
                .then(drawerModifier)
                // The whole height but a margin, like a side sheet: a shorter drawer would end partway across what
                // the viewer shows at its top and bottom, such as a bar's buttons
                .fillMaxHeight()
                .padding(end = spacing.m, top = spacing.m, bottom = spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(motion.fade()) + expandHorizontally(motion.move(), expandFrom = Alignment.End),
                exit = fadeOut(motion.fade()) + shrinkHorizontally(motion.move(), shrinkTowards = Alignment.End),
            ) {
                SidePanel(modifier = Modifier.fillMaxHeight(), fitting = panelFitting) {
                    FocusRootScope(overlay = true, closed = true) { root ->
                        // It leaves the viewer's keys alone until the keyboard is moved into it, as the viewer stays in
                        // use beside it
                        ShortcutLayerScope(root, open = root.hasFocus) {
                            Column(modifier = Modifier.fillMaxSize(), content = content)
                        }
                    }
                }
            }
        }
    }
}
