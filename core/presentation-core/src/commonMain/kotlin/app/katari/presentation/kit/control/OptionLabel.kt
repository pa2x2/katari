package app.katari.presentation.kit.control

import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.KatariTheme

/**
 * What a [ConnectedToggle] says: [label] on one line, after its [icon] or, with [marksChecked], a check while it is
 * [checked]. The check and the room on both sides of the label, [OptionSideRoom], give way where the option is too
 * narrow for them. As its narrowest width it reports the one that still holds the whole label, so a group of options
 * can tell when they no longer fit side by side.
 */
@Composable
internal fun OptionLabel(label: String, icon: ImageVector?, marksChecked: Boolean, checked: Boolean) {
    val mark = icon ?: MaterialSymbols.Rounded.Check.takeIf { marksChecked }
    val markShown = icon != null || checked
    val sideRoom = OptionSideRoom
    Layout(
        content = {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            mark?.let { Icon(it, contentDescription = null, Modifier.size(KatariTheme.sizes.iconSmall)) }
        },
        measurePolicy = remember(icon, markShown, sideRoom) {
            OptionLabelMeasurePolicy(keepsMark = icon != null, markShown = markShown, sideRoom = sideRoom)
        },
    )
}

private class OptionLabelMeasurePolicy(
    private val keepsMark: Boolean,
    private val markShown: Boolean,
    private val sideRoom: Dp,
) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val loose = constraints.copy(minWidth = 0)
        val gap = markGap()
        val textWidth = measurables.first().maxIntrinsicWidth(Constraints.Infinity)
        val mark = measurables.getOrNull(1)?.measure(loose)
        val markWidth = mark?.let { it.width + gap } ?: 0
        val showsMark = mark != null && markShown && (keepsMark || textWidth + markWidth <= constraints.maxWidth)
        val beforeText = if (showsMark) markWidth else 0
        val text = measurables.first().measure(loose.offset(horizontal = -beforeText))
        val contentWidth = beforeText + text.width
        val width = constraints.constrainWidth(contentWidth + sideRoom.roundToPx() * 2)
        val height = constraints.constrainHeight(maxOf(text.height, if (showsMark) mark.height else 0))
        return layout(width, height) {
            val start = (width - contentWidth) / 2
            if (showsMark) mark.placeRelative(start, (height - mark.height) / 2)
            text.placeRelative(start + beforeText, (height - text.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        contentWidth(measurables, height, withMark = keepsMark)

    // The check's room is kept while another option has it, so the group stays as wide whichever is checked
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        contentWidth(measurables, height, withMark = true) + sideRoom.roundToPx() * 2

    private fun IntrinsicMeasureScope.contentWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
        withMark: Boolean,
    ): Int {
        val mark = measurables.getOrNull(1)?.takeIf { withMark }
        return measurables.first().maxIntrinsicWidth(height) +
            (mark?.let { it.maxIntrinsicWidth(height) + markGap() } ?: 0)
    }

    private fun Density.markGap() = ButtonDefaults.iconSpacingFor(ToggleButtonDefaults.size.height).roundToPx()
}

/** What an option's label keeps free on each side where it has the room, past its button's own small inset. */
private val OptionSideRoom: Dp
    @Composable
    get() = ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.size, hasStartIcon = false)
        .calculateStartPadding(LayoutDirection.Ltr) - KatariTheme.spacing.xs
