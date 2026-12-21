package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.selection.secondaryClick
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color

/**
 * A tool button over media with its [label] after its icon, for a [MediaToolbar]. Its minimum intrinsic width is the
 * icon's alone, and measured narrower than the whole it leaves the label out, keeping its icon and [iconDescription]
 * rather than an ellipsis. [onLongClick] gives a long press, and a right-click, a second action, as on an icon button.
 */
@Composable
fun MediaToolbarButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    iconDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    val spacing = KatariTheme.spacing
    val gap = spacing.s
    val onMedia = ContentTone.OnMedia.color()
    ContentButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = KatariTheme.sizes.touchTargetLarge)
            .then(if (onLongClick != null) Modifier.secondaryClick(enabled, onLongClick) else Modifier),
        enabled = enabled,
        onLongClick = onLongClick,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) onMedia else KatariTheme.colors.disabled(onMedia),
        ) {
            Layout(
                content = {
                    Icon(imageVector = icon, contentDescription = iconDescription)
                    Text(text = label, role = TextRole.Label, maxLines = 1)
                },
                measurePolicy = remember(gap, spacing.m) { IconLabelMeasurePolicy(gap, side = spacing.m) },
            )
        }
    }
}

/**
 * Lays out the icon and its label with [side] room at each end. A button given less room than that, as a toolbar
 * keeping every button gives it, takes it from the ends first, so its icon keeps its size.
 */
private class IconLabelMeasurePolicy(private val gap: Dp, private val side: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gapPx = gap.roundToPx()
        val sides = side.roundToPx() * 2
        val iconPlaceable = measurables[0].measure(Constraints(maxHeight = constraints.maxHeight))
        val labelWidth = measurables[1].maxIntrinsicWidth(constraints.maxHeight)
        val labelPlaceable = measurables[1]
            .takeIf { sides + iconPlaceable.width + gapPx + labelWidth <= constraints.maxWidth }
            ?.measure(Constraints(maxWidth = labelWidth, maxHeight = constraints.maxHeight))
        val contentWidth = iconPlaceable.width + (labelPlaceable?.let { gapPx + it.width } ?: 0)
        val width = (contentWidth + sides).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = maxOf(iconPlaceable.height, labelPlaceable?.height ?: 0)
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            val start = (width - contentWidth) / 2
            iconPlaceable.placeRelative(start, (height - iconPlaceable.height) / 2)
            labelPlaceable?.placeRelative(start + iconPlaceable.width + gapPx, (height - labelPlaceable.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables[0].minIntrinsicWidth(height) + side.roundToPx() * 2

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        side.roundToPx() * 2 + measurables[0].maxIntrinsicWidth(height) + gap.roundToPx() +
            measurables[1].maxIntrinsicWidth(height)
}
