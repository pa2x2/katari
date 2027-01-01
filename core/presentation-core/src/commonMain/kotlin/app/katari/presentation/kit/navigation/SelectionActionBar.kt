package app.katari.presentation.kit.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.drawingStyle
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.layout.FrameMargins
import app.katari.presentation.kit.layout.LocalScreenFrameMargin
import app.katari.presentation.kit.layout.startPaneWidth
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.ItemActionMenuItem
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.presentation.kit.window.surfaceWidths
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** The bar around its [content], which is given the width the bar has for it. */
@Composable
private fun SelectionActionBarFrame(
    modifier: Modifier,
    overEndPane: Boolean,
    /** Whether it holds more than its one row, which a pill's round ends would cut into. */
    isCard: Boolean,
    content: @Composable (room: Dp, floating: Boolean) -> Unit,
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
                content(maxWidth, false)
            }
        }
    } else {
        val frame = if (overEndPane) LocalScreenFrameMargin.current else FrameMargins()
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                )
                // Centred over the content rather than the window when a side dock floats beside it
                .padding(start = LocalDockClearance.current.start + frame.start, end = frame.end),
        ) {
            val startPane = if (overEndPane) startPaneWidth(currentWindowLayout().width, maxWidth) else 0.dp
            Surface(
                modifier = Modifier
                    .align(BesideStartPane(startPane / maxWidth))
                    .padding(KatariTheme.spacing.m),
                container = SurfaceContainer.High,
                shape = if (isCard) KatariTheme.shapes.extraLarge else KatariTheme.shapes.full,
                shadow = true,
            ) {
                BoxWithConstraints(
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                ) {
                    content(maxWidth, true)
                }
            }
        }
    }
}

/**
 * Centred over what is beside a start pane taking [startPaneShare] of the width, reaching over that pane when it is wider
 * than the end one.
 */
private data class BesideStartPane(val startPaneShare: Float) : Alignment {
    override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection): IntOffset {
        val room = (space.width - size.width).coerceAtLeast(0)
        val fromStart = ((space.width * (1 + startPaneShare) - size.width) / 2).roundToInt().coerceIn(0, room)
        return IntOffset(
            x = if (layoutDirection == LayoutDirection.Ltr) fromStart else room - fromStart,
            y = (space.height - size.height) / 2,
        )
    }
}

/**
 * The bar of actions on a selection. In a narrow window it is raised from the bottom edge above the navigation bar and
 * shares its width between the actions; from a medium one it floats as a pill centred over the content, only as wide
 * as its actions, so they don't spread across the screen. With [overEndPane] the pill sits over the end one of two panes,
 * whose rows it acts on. It slides in and out at the bottom edge as [visible] follows the selection.
 *
 * Each of [SelectionActions.actions] is a button under its name, one that has choices opening a menu of them, and
 * [SelectionActions.overflow] is behind More. Names stay whole: where the bar has no room for all of them, as at large
 * text sizes, the last buttons go behind More too.
 *
 * With [details], such as those of the one selected chapter, the bar grows to hold them above its actions, and folds them
 * away again once they are null. They take part of the window's height at most and scroll past that. The list whose
 * item they describe keeps it clear of the grown bar with [ItemSelection.keepsInView].
 */
@Composable
fun SelectionActionBar(
    visible: Boolean,
    actions: SelectionActions,
    modifier: Modifier = Modifier,
    overEndPane: Boolean = false,
    details: (@Composable () -> Unit)? = null,
) {
    val motion = KatariTheme.motion
    // The selection is gone before the bar is, which leaves with what it held rather than with no actions or details
    var held by remember { mutableStateOf(actions to details) }
    if (visible) held = actions to details
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        val (heldActions, heldDetails) = held
        val hidden = transition.animateFloat({ motion.move() }, label = "Selection bar hidden") {
            if (it == EnterExitState.Visible) 0f else 1f
        }
        Box(Modifier.slidPastBottomEdge(hidden, entering = visible)) {
            SelectionActionBarContent(heldActions, modifier, overEndPane, heldDetails)
        }
    }
}

/**
 * Takes the room of what shows of the bar while [hidden] of it is still below the bottom edge, 0 being none. It comes in
 * by the height it starts with, as details that arrive on the way would otherwise push its buttons back down.
 */
@Composable
private fun Modifier.slidPastBottomEdge(hidden: State<Float>, entering: Boolean): Modifier {
    var startHeight by remember { mutableIntStateOf(0) }
    return layout { measurable, constraints ->
        val bar = measurable.measure(constraints)
        if (startHeight == 0) startHeight = bar.height
        // Where the motion goes past its end, the bar stays on the edge
        val below = (hidden.value.coerceAtLeast(0f) * if (entering) startHeight else bar.height).roundToInt()
        layout(bar.width, (bar.height - below).coerceAtLeast(0)) { bar.place(0, 0) }
    }
}

@Composable
private fun SelectionActionBarContent(
    actions: SelectionActions,
    modifier: Modifier,
    overEndPane: Boolean,
    details: (@Composable () -> Unit)?,
) {
    val detailsTransition = updateTransition(details, label = "Selection details")
    // Folding away, they need the card until they are gone
    val isCard = detailsTransition.currentState != null || detailsTransition.targetState != null
    SelectionActionBarFrame(modifier, overEndPane, isCard) { room, floating ->
        val overflow = actions.overflow.filter { it.isNotEmpty() }
        val fitting = fittingButtons(actions.actions.map { it.label }, hasMore = overflow.isNotEmpty(), room = room)
        val behindMore = (listOf(actions.actions.drop(fitting.count)) + overflow).filter { it.isNotEmpty() }
        // A floating bar is only as wide as its buttons
        val buttonWidth = if (floating) {
            minOf(room / fitting.places, maxOf(FloatingButtonWidth, fitting.nameWidth))
        } else {
            room / fitting.places
        }
        val buttonsWidth = buttonWidth * fitting.places
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SelectionDetails(
                details = detailsTransition,
                width = if (floating) {
                    maxOf(currentWindowLayout().surfaceWidths.selectionDetails, buttonsWidth).coerceAtMost(room)
                } else {
                    room
                },
                foldedWidth = buttonsWidth,
            )
            SelectionButtons(actions, fitting.count, behindMore, Modifier.width(buttonWidth))
        }
    }
}

/** The details above the bar's buttons, which grow out of it and fold back into it. */
@Composable
private fun SelectionDetails(details: Transition<(@Composable () -> Unit)?>, width: Dp, foldedWidth: Dp) {
    val motion = KatariTheme.motion
    val spacing = KatariTheme.spacing
    val window = currentWindowLayout()
    val maxShare = if (window.isShort) DETAILS_MAX_SHORT_WINDOW_SHARE else DETAILS_MAX_WINDOW_SHARE
    details.AnimatedContent(
        transitionSpec = {
            fadeIn(motion.fade()) togetherWith fadeOut(motion.fade()) using SizeTransform { _, _ -> motion.move() }
        },
        contentAlignment = Alignment.BottomCenter,
        contentKey = { it != null },
    ) { shown ->
        if (shown == null) {
            // As wide as the bar without them, so they only grow sideways where the bar does
            Spacer(Modifier.width(foldedWidth))
            return@AnimatedContent
        }
        val scroll = rememberScrollState()
        FocusArea(
            modifier = Modifier
                .width(width)
                .heightIn(max = window.size.height * maxShare)
                .padding(bottom = spacing.s),
            scroller = rememberFocusScroller(scroll),
        ) {
            DialogScrollEdges(scroll) {
                Box(
                    Modifier
                        .verticalScroll(scroll)
                        .animateContentSize(motion.move())
                        .padding(horizontal = spacing.m, vertical = spacing.s),
                ) {
                    shown()
                }
            }
        }
    }
}

@Composable
private fun SelectionButtons(
    actions: SelectionActions,
    count: Int,
    behindMore: List<List<ItemAction>>,
    share: Modifier,
) {
    Row {
        actions.actions.take(count).forEach { action ->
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

/** How much of the window's height the details may take, so the list keeps room to show what they are about. */
private const val DETAILS_MAX_WINDOW_SHARE = 0.45f

/** The same in a short window, where the bars leave the list much less of the height. */
private const val DETAILS_MAX_SHORT_WINDOW_SHARE = 0.3f
