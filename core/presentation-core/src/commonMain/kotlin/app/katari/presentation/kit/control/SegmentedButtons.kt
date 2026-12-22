package app.katari.presentation.kit.control

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * A row of mutually exclusive options, drawn as one connected group of equally wide toggle buttons like
 * [ConnectedToggleRow]. [icon] draws an icon before each label in place of the selection check, such as the arrows of
 * a sort direction. [description] is read out instead of a label that is abbreviated to fit, such as "Descending" for
 * "Desc". The selected option's check gives way to its label when the segment is too narrow for both, and past four
 * options it is left out, so the selected one is marked by its fill alone, such as a daily goal's six durations. Where
 * even the labels don't fit side by side, as at large text sizes, the options become a list.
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
    ConnectedSegments(modifier) { stacked ->
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            val spoken = description?.invoke(option)
            ConnectedToggle(
                checked = isSelected,
                onCheckedChange = { onSelect(option) },
                index = index,
                count = options.size,
                stacked = stacked,
                label = label(option),
                icon = icon?.invoke(option),
                enabled = enabled,
                marksChecked = showCheck,
                modifier = if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier,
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
    ConnectedSegments(modifier) { stacked ->
        options.forEachIndexed { index, option ->
            val spoken = description(option)
            ConnectedToggle(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                index = index,
                count = options.size,
                stacked = stacked,
                label = null,
                icon = icon(option),
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = spoken },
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
    ConnectedSegments(modifier) { stacked ->
        options.forEachIndexed { index, option ->
            val checked = option in selected
            ConnectedToggle(
                checked = checked,
                onCheckedChange = { onToggle(option, it) },
                index = index,
                count = options.size,
                stacked = stacked,
                label = label(option),
                icon = null,
                enabled = enabled,
                marksChecked = true,
            )
        }
    }
}

private const val MAX_CHECKED_OPTIONS = 4
