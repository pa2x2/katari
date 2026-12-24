package app.katari.presentation.kit.navigation

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.drawingStyle
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.selection.ItemActionMenuItem
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The bar around its row of actions, which is given the width the bar has for them. */
@Composable
private fun SelectionActionBarFrame(
    modifier: Modifier,
    overEndPane: Boolean,
    actions: @Composable (room: Dp, floating: Boolean) -> Unit,
) {
    if (currentWindowLayout().width == WindowWidth.Compact) {
        Surface(
            modifier = modifier,
            container = SurfaceContainer.High,
            shape = KatariTheme.shapes.extraLargeTop,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = KatariTheme.spacing.s, vertical = KatariTheme.spacing.m),
            ) {
                actions(maxWidth, false)
            }
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                )
                // Centred over the content rather than the window when a side dock floats beside it
                .padding(start = LocalDockClearance.current.start)
                .padding(KatariTheme.spacing.m),
            contentAlignment = if (overEndPane) OverEndPane else Alignment.Center,
        ) {
            Surface(
                container = SurfaceContainer.High,
                shape = KatariTheme.shapes.full,
                shadow = true,
            ) {
                BoxWithConstraints(
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                ) {
                    actions(maxWidth, true)
                }
            }
        }
    }
}

/** Centred over the end half, reaching over the start one when it has more actions than the end one holds. */
private val OverEndPane = Alignment { size, space, layoutDirection ->
    val room = space.width - size.width
    val fromStart = (space.width * 3 / 4 - size.width / 2).coerceIn(0, room.coerceAtLeast(0))
    IntOffset(
        x = if (layoutDirection == LayoutDirection.Ltr) fromStart else room - fromStart,
        y = (space.height - size.height) / 2,
    )
}

/**
 * The bar of actions on a selection. In a narrow window it is raised from the bottom edge above the navigation bar and
 * shares its width between the actions; from a medium one it floats as a pill centred over the content, only as wide
 * as its actions, so they don't spread across the screen. With [overEndPane] the pill sits over the end one of two panes,
 * whose rows it acts on. Show and hide it with the selection.
 *
 * Each of [SelectionActions.actions] is a button under its name, one that has choices opening a menu of them, and
 * [SelectionActions.overflow] is behind More. Names stay whole: where the bar has no room for all of them, as at large
 * text sizes, the last buttons go behind More too.
 */
@Composable
fun SelectionActionBar(
    actions: SelectionActions,
    modifier: Modifier = Modifier,
    overEndPane: Boolean = false,
) {
    SelectionActionBarFrame(modifier, overEndPane) { room, floating ->
        val overflow = actions.overflow.filter { it.isNotEmpty() }
        val fitting = fittingButtons(actions.actions.map { it.label }, hasMore = overflow.isNotEmpty(), room = room)
        val behindMore = (listOf(actions.actions.drop(fitting.count)) + overflow).filter { it.isNotEmpty() }
        Row {
            // A floating bar is only as wide as its buttons
            val share = if (floating) {
                Modifier.width(minOf(room / fitting.places, maxOf(FloatingButtonWidth, fitting.nameWidth)))
            } else {
                Modifier.weight(1f)
            }
            actions.actions.take(fitting.count).forEach { action ->
                SelectionButton(
                    label = action.label,
                    icon = action.icon,
                    modifier = share,
                    onClick = action.onClick,
                    menu = if (action.choices.isEmpty()) {
                        null
                    } else {
                        { action.choices.forEach { DropdownMenuItem(it.label, it.onClick, icon = it.icon) } }
                    },
                )
            }
            if (behindMore.isNotEmpty()) {
                SelectionButton(
                    label = stringResource(MR.strings.label_more),
                    icon = MaterialSymbols.Rounded.MoreVert,
                    modifier = share,
                    menu = {
                        behindMore.forEachIndexed { index, group ->
                            if (index > 0) DropdownMenuDivider()
                            group.forEach { ItemActionMenuItem(it) }
                        }
                    },
                )
            }
        }
    }
}

/** The first [count] of a bar's buttons, which with More take [places] places, each at least [nameWidth] wide. */
private class FittingButtons(val count: Int, val places: Int, val nameWidth: Dp)

/** As many of the buttons named [labels] as fit in [room] with every name whole on at most two lines, but at least one. */
@Composable
private fun fittingButtons(labels: List<String>, hasMore: Boolean, room: Dp): FittingButtons {
    val more = stringResource(MR.strings.label_more)
    val measurer = rememberTextMeasurer()
    val style = TextRole.Badge.drawingStyle
    val density = LocalDensity.current
    val margin = KatariTheme.spacing.xxs * 2
    return remember(labels, more, hasMore, room, measurer, style, density) {
        fun widthOf(label: String): Dp {
            val words = label.split(' ')
            fun lineWidth(line: List<String>) = measurer.measure(line.joinToString(" "), style, maxLines = 1).size.width
            val width = (1..words.size).minOf { maxOf(lineWidth(words.take(it)), lineWidth(words.drop(it))) }
            return with(density) { width.toDp() } + margin
        }
        val widths = labels.map(::widthOf)
        val moreWidth = widthOf(more)
        fun fitting(count: Int): FittingButtons {
            val showsMore = hasMore || count < labels.size
            val shown = widths.take(count) + listOf(moreWidth).filter { showsMore }
            return FittingButtons(count, places = shown.size.coerceAtLeast(1), nameWidth = shown.maxOrNull() ?: margin)
        }
        (labels.size downTo 2).map(::fitting).firstOrNull { it.nameWidth <= room / it.places }
            ?: fitting(labels.size.coerceAtMost(1))
    }
}

/** A button of the bar: [icon] over its name. Given a [menu], pressing it opens that instead of calling [onClick]. */
@Composable
private fun SelectionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit = {},
    menu: (@Composable ColumnScope.() -> Unit)? = null,
) {
    var menuShown by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .heightIn(min = KatariTheme.sizes.touchTarget)
            .clickTarget()
            .combinedClickable(
                interactionSource = null,
                indication = framedRipple(bounded = false, focusRingShape = KatariTheme.shapes.small),
                role = Role.Button,
                // Held down, a button does nothing rather than acting as a tap on release
                onLongClick = {},
                onClick = if (menu == null) onClick else ({ menuShown = true }),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(imageVector = icon, contentDescription = null)
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = KatariTheme.spacing.xxs),
                role = TextRole.Badge,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                wholeWords = true,
            )
        }
        if (menu != null) DropdownMenu(menuShown, onDismissRequest = { menuShown = false }, content = menu)
    }
}

private val FloatingButtonWidth = 88.dp
