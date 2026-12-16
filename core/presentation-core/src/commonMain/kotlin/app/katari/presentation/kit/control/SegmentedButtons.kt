package app.katari.presentation.kit.control

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.layout.RowListMaxWidth
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A row of mutually exclusive options, drawn as one connected group of equally wide toggle buttons like
 * [ConnectedToggleRow]. [icon] draws an icon before each label in place of the selection check, such as the arrows of
 * a sort direction. [description] is read out instead of a label that is abbreviated to fit, such as "Descending" for
 * "Desc". The selected option's check gives way to its label when the segment is too narrow for both, and past four
 * options it is left out, so the selected one is marked by its fill alone, such as a daily goal's six durations.
 */
@Composable
fun <T> SegmentedButtons(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ((T) -> ImageVector)? = null,
    description: (@Composable (T) -> String)? = null,
) {
    val showCheck = options.size <= MAX_CHECKED_OPTIONS
    // A segment with no icon is just its label, so it doesn't reserve the inset an icon needs: split six ways, that inset
    // leaves three-character labels no room and they vanish.
    val labelInset = PaddingValues(horizontal = KatariTheme.spacing.xs)
    ConnectedRow(modifier) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            val spoken = description?.invoke(option)
            val optionIcon = icon?.invoke(option)
            val marksChecked = optionIcon == null && showCheck
            ConnectedToggle(
                checked = isSelected,
                onCheckedChange = { onSelect(option) },
                index = index,
                count = options.size,
                label = label(option),
                icon = optionIcon,
                enabled = enabled,
                contentPadding = if (optionIcon == null && !(marksChecked && isSelected)) labelInset else null,
                marksChecked = marksChecked,
                modifier = Modifier
                    .weight(1f)
                    .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier),
            )
        }
    }
}

/**
 * A row of mutually exclusive options drawn like [SegmentedButtons] but shown by their [icon] alone, for a control that
 * sits beside the value it qualifies in a narrow row, such as a sort's direction arrows beside the sort. [description]
 * names each option for assistive tools.
 */
@Composable
fun <T> SegmentedIconButtons(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: (T) -> ImageVector,
    description: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ConnectedRow(modifier) {
        options.forEachIndexed { index, option ->
            val spoken = description(option)
            ConnectedToggle(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                index = index,
                count = options.size,
                label = null,
                icon = icon(option),
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = spoken },
            )
        }
    }
}

/** A row of options that can each be on or off, drawn like [SegmentedButtons]. */
@Composable
fun <T> MultiSegmentedButtons(
    options: List<T>,
    selected: Set<T>,
    onToggle: (T, Boolean) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ConnectedRow(modifier) {
        options.forEachIndexed { index, option ->
            val checked = option in selected
            ConnectedToggle(
                checked = checked,
                onCheckedChange = { onToggle(option, it) },
                index = index,
                count = options.size,
                label = label(option),
                icon = null,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                marksChecked = true,
            )
        }
    }
}

// As wide as the widest option needs for every option, unless the caller stretches the row. Stretched, it stops at a
// row column's width: past that the options drift too far apart to read as one choice.
@Composable
private fun ConnectedRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = RowListMaxWidth)
            .then(modifier)
            .selectableGroup()
            .width(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        content = content,
    )
}

private const val MAX_CHECKED_OPTIONS = 4
