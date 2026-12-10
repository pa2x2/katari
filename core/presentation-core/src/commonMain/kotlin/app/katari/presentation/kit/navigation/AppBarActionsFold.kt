package app.katari.presentation.kit.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutIdParentData
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * How many of an [AppBarActions]' icon actions, counted from the end of its list, sit in its ⋮ menu because the bar
 * has no room for them. [AppBarActionsRow] sets it while laying the bar out; the actions read it to list those actions
 * in the menu and to open what they anchor from ⋮ instead.
 */
internal class AppBarActionFold {
    var folded by mutableIntStateOf(0)
}

/**
 * Marks a child of [AppBarActionsRow] that [fold] owns: an icon action that may fold, or the ⋮ button, which shows
 * once something folds or when [menuHasActions] says its menu has actions of its own.
 */
internal class AppBarActionSlot(val fold: AppBarActionFold, val isOverflow: Boolean, val menuHasActions: Boolean)

internal fun Modifier.appBarActionSlot(slot: AppBarActionSlot): Modifier = layoutId(slot)

/** True inside [AppBarActionsRow], whose layout places an [AppBarActions]' ⋮ only when it is needed. */
internal val LocalFoldsAppBarActions = staticCompositionLocalOf { false }

/**
 * A bar's actions laid out at its end, folding icon actions into ⋮ from the end of their list while they would leave
 * less than [reservedWidth] of the bar's width before them. Only the actions of one [AppBarActions] fold; anything else
 * in the row, such as the profile button, and ⋮ itself always show.
 */
@Composable
internal fun AppBarActionsRow(reservedWidth: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFoldsAppBarActions provides true) {
        Layout(content, measurePolicy = remember(reservedWidth) { AppBarActionsMeasurePolicy(reservedWidth) })
    }
}

/**
 * Lays out an [AppBarActionsRow]. Its intrinsic widths span the row with everything folded and with nothing folded, so
 * a layout that shares the bar with other content, such as a label, can leave the actions what they need at least.
 * They are worked out apart from measuring, which sets the fold, so asking for them doesn't move actions in or out
 * of the menu.
 */
private class AppBarActionsMeasurePolicy(private val reservedWidth: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val row = ActionsRow(measurables.map { it.actionSlot }, placeables.map { it.width })
        val folded = row.foldedWithin(constraints.maxWidth - reservedWidth.roundToPx())
        row.fold?.folded = folded
        val shown = row.shown(folded)
        val height = shown.maxOfOrNull { placeables[it].height } ?: 0
        return layout(shown.sumOf { placeables[it].width }, height) {
            var x = 0
            shown.forEach {
                val placeable = placeables[it]
                placeable.placeRelative(x, (height - placeable.height) / 2)
                x += placeable.width
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        intrinsicRow(measurables, height).narrowest

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        intrinsicRow(measurables, height).widest

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicHeight(Constraints.Infinity) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicHeight(Constraints.Infinity) } ?: 0

    private fun intrinsicRow(measurables: List<IntrinsicMeasurable>, height: Int) = ActionsRow(
        measurables.map { it.actionSlot },
        measurables.map { it.maxIntrinsicWidth(height) },
    )
}

private val IntrinsicMeasurable.actionSlot get() = (parentData as? LayoutIdParentData)?.layoutId as? AppBarActionSlot

/** The children of an [AppBarActionsRow], by what each is to the fold, and their [widths]. */
private class ActionsRow(slots: List<AppBarActionSlot?>, private val widths: List<Int>) {
    val fold = slots.mapNotNull { it?.fold }.distinct().singleOrNull()
    private val icons = slots.indices.filter { slots[it]?.isOverflow == false }
    private val overflow = slots.indexOfFirst { it?.isOverflow == true }
    private val menuHasActions = overflow >= 0 && slots[overflow]!!.menuHasActions
    private val maxFolded = if (fold == null) 0 else icons.size

    val narrowest get() = widthFolding(maxFolded)
    val widest get() = widthFolding(0)

    /** How many icon actions fold for the rest to fit in [room], or all of them when even that doesn't fit. */
    fun foldedWithin(room: Int): Int = (0..maxFolded).firstOrNull { widthFolding(it) <= room } ?: maxFolded

    /** The children that show, in order, while [folded] icon actions sit in the menu. */
    fun shown(folded: Int): List<Int> {
        val hidden = icons.takeLast(folded).toMutableSet()
        if (overflow >= 0 && folded == 0 && !menuHasActions) hidden += overflow
        return widths.indices.filter { it !in hidden }
    }

    private fun widthFolding(count: Int): Int = shown(count).sumOf { widths[it] }
}
