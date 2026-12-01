package app.katari.presentation.kit.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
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
        Layout(content) { measurables, constraints ->
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
            val slots = measurables.map { it.layoutId as? AppBarActionSlot }
            val fold = slots.mapNotNull { it?.fold }.distinct().singleOrNull()
            val icons = slots.indices.filter { slots[it]?.isOverflow == false }
            val overflow = slots.indexOfFirst { it?.isOverflow == true }
            val menuHasActions = overflow >= 0 && slots[overflow]!!.menuHasActions
            val others = slots.indices.filter { slots[it] == null }.sumOf { placeables[it].width }
            val room = constraints.maxWidth - reservedWidth.roundToPx()

            fun widthFolding(count: Int): Int {
                val shownIcons = icons.dropLast(count).sumOf { placeables[it].width }
                val overflowWidth = if (overflow >= 0 &&
                    (count > 0 || menuHasActions)
                ) {
                    placeables[overflow].width
                } else {
                    0
                }
                return others + shownIcons + overflowWidth
            }
            val folded = if (fold == null) {
                0
            } else {
                (0..icons.size).firstOrNull { widthFolding(it) <= room } ?: icons.size
            }
            fold?.folded = folded

            val hidden = icons.takeLast(folded).toMutableSet()
            if (overflow >= 0 && folded == 0 && !menuHasActions) hidden += overflow
            val shown = placeables.indices.filter { it !in hidden }
            val height = shown.maxOfOrNull { placeables[it].height } ?: 0
            layout(shown.sumOf { placeables[it].width }, height) {
                var x = 0
                shown.forEach {
                    val placeable = placeables[it]
                    placeable.placeRelative(x, (height - placeable.height) / 2)
                    x += placeable.width
                }
            }
        }
    }
}
