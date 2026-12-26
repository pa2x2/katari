package app.katari.presentation.kit.control

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.focus.selectedPlace
import app.katari.presentation.kit.layout.HorizontalScrollbarFrame
import app.katari.presentation.kit.layout.animateScrollToItemInMiddle
import app.katari.presentation.kit.list.LocalInRowGroup
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.navigation.fadeScrolledEdges
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A scrolling row of options drawn as one connected group of toggle buttons, such as the library's content types. The
 * selected option rounds out into a pill and carries a check. The row scrolls the selected option into view when it
 * changes elsewhere, such as by swiping the pages it picks between. A row under others that start elsewhere, such as a
 * catalogue's listings, takes their margin as [contentPadding].
 */
@Composable
fun <T> ConnectedToggleRow(
    options: List<T>,
    key: (T) -> Any,
    selected: (T) -> Boolean,
    onClick: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = KatariTheme.spacing.l),
) {
    val listState = rememberLazyListState()
    val selectedIndex = options.indexOfFirst(selected)
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItemInMiddle(selectedIndex)
    }
    OneTabStop(modifier) {
        HorizontalScrollbarFrame(listState, Modifier, ownMargin = KatariTheme.spacing.xs) { rowModifier ->
            LazyRow(
                modifier = rowModifier.fadeScrolledEdges(listState, Orientation.Horizontal),
                state = listState,
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                itemsIndexed(options, key = { _, option -> key(option) }) { index, option ->
                    val checked = selected(option)
                    ConnectedToggle(
                        checked = checked,
                        onCheckedChange = { onClick(option) },
                        index = index,
                        count = options.size,
                        label = label(option),
                        icon = null,
                        marksChecked = true,
                    )
                }
            }
        }
    }
}

/**
 * A few options drawn as one connected group that sits inline with other controls, such as a search's Pinned / All
 * next to its own filter chip. Unlike [ConnectedToggleRow] it doesn't scroll: options that don't fit side by side, as
 * at large text sizes, become a list. None may be [selected] while something outside the group is in effect, such as a
 * catalogue's filtered results.
 */
@Composable
fun <T> ConnectedToggleGroup(
    options: List<T>,
    selected: (T) -> Boolean,
    onClick: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    ConnectedSegments(modifier, equalShares = false) { stacked ->
        options.forEachIndexed { index, option ->
            ConnectedToggle(
                checked = selected(option),
                onCheckedChange = { onClick(option) },
                index = index,
                count = options.size,
                label = label(option),
                icon = null,
                stacked = stacked,
                marksChecked = true,
            )
        }
    }
}

/**
 * One option of a connected group: [index] of [count] picks which corners it rounds, along a line or, [stacked], down a
 * list. Without a [label] the option is its [icon] alone, and the caller describes it to assistive tools.
 * [marksChecked] puts a check before the label while the option is checked; the fill already shows that, so the check
 * gives way when the option has no room for it beside the label, such as three choices in a popover.
 */
@Composable
internal fun ConnectedToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    label: String?,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stacked: Boolean = false,
    marksChecked: Boolean = false,
) {
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.clickTarget(enabled, selectedPlace(checked)),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        shapes = if (stacked) stackedShapes(index, count) else connectedShapes(index, count),
        colors = connectedToggleColors(),
        contentPadding = if (label != null) {
            PaddingValues(horizontal = KatariTheme.spacing.xs)
        } else {
            ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.size, hasStartIcon = false)
        },
    ) {
        if (label != null) {
            OptionLabel(label, icon, marksChecked, checked)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(KatariTheme.sizes.iconSmall))
        }
    }
}

@Composable
private fun connectedToggleColors(): ToggleButtonColors {
    val colors = KatariTheme.colors
    // Unchecked options fill the step above what they sit on. A sheet's row group cards are already the highest step,
    // so options on them fill the step below instead of vanishing into the card.
    val onHighestCard = LocalInRowGroup.current && LocalRowGroupContainer.current == SurfaceContainer.Highest
    return ToggleButtonDefaults.colors(
        containerColor = if (onHighestCard) colors.surfaceContainerHigh else colors.surfaceContainerHighest,
        contentColor = colors.onSurfaceVariant,
        checkedContainerColor = colors.secondaryContainer,
        checkedContentColor = colors.onSecondaryContainer,
        disabledContainerColor = colors.disabledContainer,
        disabledContentColor = colors.disabledContent,
    )
}

@Composable
private fun connectedShapes(index: Int, count: Int): ToggleButtonShapes = when {
    count == 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

@Composable
private fun stackedShapes(index: Int, count: Int): ToggleButtonShapes {
    val inner = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val top = if (index == 0) OuterCorner else InnerCorner
    val bottom = if (index == count - 1) OuterCorner else InnerCorner
    return inner.copy(shape = RoundedCornerShape(top, top, bottom, bottom))
}

private val OuterCorner = CornerSize(percent = 50)

// The corners Material gives a connected group's options where they meet
private val InnerCorner = CornerSize(8.dp)
