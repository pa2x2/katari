package app.katari.presentation.kit.control

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.offset
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.HorizontalScrollbarFrame
import app.katari.presentation.kit.layout.animateScrollToItemInMiddle
import app.katari.presentation.kit.list.LocalInRowGroup
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.navigation.fadeScrolledEdges
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A scrolling row of options drawn as one connected group of toggle buttons, such as the library's content types. The
 * selected option rounds out into a pill and carries a check. The row scrolls the selected option into view when it
 * changes elsewhere, such as by swiping the pages it picks between.
 */
@Composable
fun <T> ConnectedToggleRow(
    options: List<T>,
    key: (T) -> Any,
    selected: (T) -> Boolean,
    onClick: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val selectedIndex = options.indexOfFirst(selected)
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItemInMiddle(selectedIndex)
    }
    HorizontalScrollbarFrame(listState, modifier, ownMargin = KatariTheme.spacing.xs) { rowModifier ->
        LazyRow(
            modifier = rowModifier.fadeScrolledEdges(listState, Orientation.Horizontal),
            state = listState,
            contentPadding = PaddingValues(horizontal = KatariTheme.spacing.l),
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

/**
 * A few options drawn as one connected group that sits inline with other controls, such as a search's Pinned / All
 * next to its own filter chip. Unlike [ConnectedToggleRow] it doesn't scroll, so keep it to options that fit. None may
 * be [selected] while something outside the group is in effect, such as a catalogue's filtered results.
 */
@Composable
fun <T> ConnectedToggleGroup(
    options: List<T>,
    selected: (T) -> Boolean,
    onClick: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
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

/**
 * One option of a connected group: [index] of [count] picks which corners it rounds. Without a [label] the option is its
 * [icon] alone, and the caller describes it to assistive tools. [marksChecked] puts a check before the label while the
 * option is checked; the fill already shows that, so the check gives way when the option has no room for it beside the
 * label, such as three choices in a popover.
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
    contentPadding: PaddingValues? = null,
    marksChecked: Boolean = false,
) {
    val check = marksChecked && checked && label != null
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        shapes = connectedShapes(index, count),
        colors = connectedToggleColors(),
        icon = icon?.takeIf { label != null }?.let {
            { Icon(it, contentDescription = null, Modifier.size(KatariTheme.sizes.iconSmall)) }
        },
        contentPadding = contentPadding
            ?: ToggleButtonDefaults.contentPaddingFor(
                ToggleButtonDefaults.size,
                hasStartIcon = (icon != null || check) && label != null,
            ),
    ) {
        if (label != null && check) {
            CheckedLabel(label)
        } else if (label != null) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(KatariTheme.sizes.iconSmall))
        }
    }
}

@Composable
private fun CheckedLabel(label: String) {
    val spacing = ButtonDefaults.iconSpacingFor(ToggleButtonDefaults.size.height)
    Layout(
        content = {
            Icon(MaterialSymbols.Rounded.Check, contentDescription = null, Modifier.size(KatariTheme.sizes.iconSmall))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    ) { (checkMeasurable, textMeasurable), constraints ->
        val loose = constraints.copy(minWidth = 0)
        val check = checkMeasurable.measure(loose)
        val checkWidth = check.width + spacing.roundToPx()
        val fits = checkWidth + textMeasurable.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth
        val text = textMeasurable.measure(if (fits) loose.offset(horizontal = -checkWidth) else loose)
        val width = if (fits) checkWidth + text.width else text.width
        val height = maxOf(text.height, if (fits) check.height else 0)
        layout(width, height) {
            if (fits) check.placeRelative(0, (height - check.height) / 2)
            text.placeRelative(width - text.width, (height - text.height) / 2)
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
    )
}

@Composable
private fun connectedShapes(index: Int, count: Int): ToggleButtonShapes = when {
    count == 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}
