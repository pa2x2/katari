package app.katari.presentation.kit.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A one-row bar: [navigation] at the start, [title] after it and [actions] at the end, on [containerColor]. Material's
 * bar measures the actions first and gives the title what they leave, so a title was cut while icons still had room
 * in ⋮. This measures the title first: the actions get what is left after the title's one line, or after
 * [titleMinWidth] for a title that takes whatever it is given, such as a search field, and fold into ⋮ to fit it. The
 * title is cut only once every icon that can fold has.
 */
@Composable
internal fun AppBarRow(
    navigation: @Composable () -> Unit,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    containerColor: Color,
    titleMinWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = KatariTheme.colors
    // A field is a filled shape, so its edge lines up with the cards and covers below, which sit this far in
    val fieldInset = KatariTheme.spacing.m - EdgePadding
    Layout(
        content = {
            Box(Modifier.layoutId(AppBarSlot.Navigation).padding(start = EdgePadding)) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = navigation)
            }
            Box(Modifier.layoutId(AppBarSlot.Title).padding(horizontal = EdgePadding)) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                }
            }
            Box(Modifier.layoutId(AppBarSlot.Actions).padding(end = EdgePadding)) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
        },
        modifier = modifier
            .background(containerColor)
            .semantics { isTraversalGroup = true }
            // Taps on the bar's empty parts stay on the bar instead of reaching content scrolled under it
            .pointerInput(Unit) {}
            .windowInsetsPadding(AppBarInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .clipToBounds(),
        measurePolicy = remember(titleMinWidth, fieldInset) { AppBarRowMeasurePolicy(titleMinWidth, fieldInset) },
    )
}

private enum class AppBarSlot { Navigation, Title, Actions }

// Material's: the bar's edges keep 4dp, and a title without an up button starts 16dp in, its own 4dp included
private val EdgePadding = 4.dp
private val TitleInset = 12.dp

private class AppBarRowMeasurePolicy(private val titleMinWidth: Dp, private val fieldInset: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val barHeight = TopAppBarDefaults.TopAppBarExpandedHeight.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val navigation = measurables.slot(AppBarSlot.Navigation).measure(loose)
        val titleMeasurable = measurables.slot(AppBarSlot.Title)
        val actionsMeasurable = measurables.slot(AppBarSlot.Actions)
        val isField = titleMinWidth > 0.dp
        val start = maxOf((if (isField) fieldInset else TitleInset).roundToPx(), navigation.width)
        val titleRoom = if (isField) {
            (titleMinWidth + EdgePadding * 2).roundToPx()
        } else {
            titleMeasurable.maxIntrinsicWidth(barHeight)
        }
        // Everything folded is the least the actions take, ⋮ and anything that never folds, such as the avatar
        val actionsWidth = maxOf(width - start - titleRoom, actionsMeasurable.minIntrinsicWidth(barHeight))
        val actions = actionsMeasurable.measure(loose.copy(maxWidth = actionsWidth.coerceIn(0, width)))
        // Without actions, a field ends as far from the bar's edge as it starts
        val end = if (isField) maxOf(fieldInset.roundToPx(), actions.width) else actions.width
        val title = titleMeasurable.measure(loose.copy(maxWidth = (width - start - end).coerceAtLeast(0)))
        val height = maxOf(barHeight, title.height)
        return layout(width, height) {
            navigation.placeRelative(0, (height - navigation.height) / 2)
            title.placeRelative(start, (height - title.height) / 2)
            actions.placeRelative(width - actions.width, (height - actions.height) / 2)
        }
    }

    private fun List<Measurable>.slot(slot: AppBarSlot) = first { it.layoutId == slot }
}
