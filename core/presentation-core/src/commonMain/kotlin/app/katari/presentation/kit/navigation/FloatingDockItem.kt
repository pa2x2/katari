package app.katari.presentation.kit.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.focus.selectedPlace
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.theme.KatariSizes
import app.katari.presentation.kit.theme.KatariSpacing
import app.katari.presentation.kit.theme.KatariTheme

/** The items of a [FloatingDock], laid out along its [DockPlacement]; [FloatingDockItem] fills either. */
sealed interface DockScope

internal class BottomDockScope(val row: RowScope) : DockScope

internal class SideDockScope(val column: ColumnScope) : DockScope

/**
 * One destination of a [FloatingDock]. Only the selected one shows its [label] on a tonal panel: beside the icon at the
 * bottom, where it gives up label width first when the dock runs out of room, and under the icon at the side. [icon] is
 * a slot so a destination can animate its icon or carry a badge, and [menu] holds a dropdown anchored to the item. A
 * screen reader says [label] whether it shows or not, so the icon itself needs no description.
 */
@Composable
fun DockScope.FloatingDockItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    menu: (@Composable () -> Unit)? = null,
) {
    val motion = KatariTheme.motion
    val colors = KatariTheme.colors
    val container by animateColorAsState(
        targetValue = colors.secondaryContainer.copy(alpha = if (selected) 1f else 0f),
        animationSpec = motion.fade(),
        label = "dockItemContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        animationSpec = motion.fade(),
        label = "dockItemContent",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val selectable = Modifier.clickTarget(place = selectedPlace(selected)).selectable(
        selected = selected,
        onClick = onClick,
        role = Role.Tab,
        interactionSource = interactionSource,
        indication = null,
    )
    val scopeModifier = when (this) {
        is BottomDockScope -> with(row) { if (selected) Modifier.weight(1f, fill = false) else Modifier }
        is SideDockScope -> Modifier
    }
    Box(modifier = modifier.then(scopeModifier)) {
        // The fill and its ripple sit behind the item rather than clipping it, so an icon's badge can overhang
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .clip(KatariTheme.shapes.large)
                .background(container)
                .indication(interactionSource, framedRipple(focusRingShape = KatariTheme.shapes.large)),
        )
        val namedIcon = @Composable {
            Box {
                Box(Modifier.matchParentSize().semantics { contentDescription = label })
                icon()
            }
        }
        CompositionLocalProvider(LocalContentColor provides content) {
            when (this@FloatingDockItem) {
                is BottomDockScope -> Row(
                    modifier = selectable
                        .height(KatariTheme.sizes.touchTarget)
                        .padding(horizontal = DockItemPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    namedIcon()
                    AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn(motion.fade()) + expandHorizontally(motion.moveSmall()),
                        exit = fadeOut(motion.fade()) + shrinkHorizontally(motion.moveSmall()),
                    ) {
                        FittingDockLabel(label, startGap = KatariTheme.spacing.s)
                    }
                }
                is SideDockScope -> Column(
                    modifier = selectable
                        .width(SideDockItemWidth)
                        .heightIn(min = KatariTheme.sizes.touchTarget)
                        .padding(vertical = KatariTheme.spacing.m),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    namedIcon()
                    AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn(motion.fade()) + expandVertically(motion.moveSmall()),
                        exit = fadeOut(motion.fade()) + shrinkVertically(motion.moveSmall()),
                    ) {
                        FittingDockLabel(
                            label = label,
                            modifier = Modifier.padding(horizontal = KatariTheme.spacing.xs),
                            topGap = KatariTheme.spacing.xs,
                        )
                    }
                }
            }
        }
        if (menu != null) {
            // The menu anchors to a box moved past the dock's padding, so it opens clear of the dock, not over its edge:
            // above a bottom dock, and beside a side dock from the item's top, flipping to end there when there's no room
            val menuOffset = DockPadding + DockMenuGap
            val anchor = when (this@FloatingDockItem) {
                is BottomDockScope ->
                    Modifier
                        .matchParentSize()
                        .offset(y = -menuOffset)
                is SideDockScope ->
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = menuOffset)
                        .size(0.dp)
            }
            Box(modifier = anchor) { menu() }
        }
    }
}

private val DockItemPadding = 14.dp
private val DockMenuGap = KatariSpacing.xs

/** Wide enough for the English labels under the icon, such as "Updates"; see [FittingDockLabel] for longer ones. */
internal val SideDockItemWidth: Dp = KatariSizes.touchTarget + KatariSpacing.xxl
