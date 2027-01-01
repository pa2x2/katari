package app.katari.presentation.kit.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.surface.HorizontalDivider
import app.katari.presentation.kit.surface.VerticalDivider
import app.katari.presentation.kit.theme.KatariSizes
import app.katari.presentation.kit.theme.KatariSpacing
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Where the home destinations sit. A [FloatingDock] floats across the bottom edge of a narrow window ([Bottom]), or
 * down the start edge of a wider one ([Side]), where it takes no height and stays under the thumb; the same panel and
 * items serve both, so folding a foldable only moves it. From Expanded windows on
 * ([app.katari.presentation.kit.window.WindowLayout.usesSidebar]) a [Sidebar] runs the full height of the start edge
 * instead, with room to name every destination.
 */
enum class DockPlacement { Bottom, Side, Sidebar }

/**
 * Lays [dock], a [FloatingDock] or at [DockPlacement.Sidebar] a [Sidebar], over [content] at the [placement] edge.
 * Content scrolls on under a floating dock: every [Scaffold] inside adds the dock's footprint to its bottom padding or
 * the room on its start side and keeps its FAB and snackbars clear of it, for as long as the dock shows. It shows while
 * [dockVisible] holds and the content shown, or the screen shown when a navigator swaps them in [DockedScreen]s, hides
 * no docks: content that fills the window, a [FullWindowContent], hides them by itself, and a selection hides a
 * floating one ([HideDocksForSelection]). The app has one; screens don't add docks of their own.
 */
@Composable
fun FloatingDockHost(
    dockVisible: Boolean,
    dock: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    placement: DockPlacement = DockPlacement.Bottom,
    content: @Composable () -> Unit,
) {
    // Docks nest, a bottom one in the home tabs inside the side one of the whole app, so each adds to what's outside it
    val outer = LocalDockClearance.current
    val docked = outer.withDock(placement)
    val outerOnScreen = LocalDockOnScreen.current
    val dockedOnScreen = outerOnScreen.withDock(placement)
    val outerHideRequests = LocalDockHideRequests.current
    val hideRequests = remember(outerHideRequests) { DockHideRequests(outerHideRequests) }
    val screens = remember { DockHostScreens() }
    val shown = dockVisible && !hideRequests.hides(placement) && screens.shown?.hides(placement) != true
    val endSelections: () -> Unit = remember(hideRequests, screens) {
        {
            hideRequests.endSelections()
            screens.shown?.endSelections()
        }
    }
    Box(modifier = modifier) {
        CompositionLocalProvider(
            LocalDockClearance provides if (shown) docked else outer,
            LocalDockOnScreen provides if (shown) dockedOnScreen else outerOnScreen,
            LocalDockHideRequests provides hideRequests,
            LocalDockHostRoom provides DockHostRoom(
                outer = outer,
                docked = docked,
                outerOnScreen = outerOnScreen,
                dockedOnScreen = dockedOnScreen,
                dockVisible = dockVisible,
                placement = placement,
                screens = screens,
            ),
            content = content,
        )
        CompositionLocalProvider(LocalEndDockSelections provides endSelections) {
            val motion = KatariTheme.motion
            when (placement) {
                DockPlacement.Bottom -> AnimatedVisibility(
                    visible = shown,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(motion.move()) { it } + fadeIn(motion.fade()),
                    exit = slideOutVertically(motion.move()) { it } + fadeOut(motion.fade()),
                ) { dock() }
                DockPlacement.Side, DockPlacement.Sidebar -> {
                    val outward = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1 else -1
                    AnimatedVisibility(
                        visible = shown,
                        modifier = Modifier.align(
                            if (placement == DockPlacement.Side) Alignment.CenterStart else Alignment.TopStart,
                        ),
                        enter = slideInHorizontally(motion.move()) { outward * it } + fadeIn(motion.fade()),
                        exit = slideOutHorizontally(motion.move()) { outward * it } + fadeOut(motion.fade()),
                    ) { FocusArea(besidePage = true) { dock() } }
                }
            }
        }
    }
}

/**
 * The home destinations on a panel floating at the [placement] edge, centred and only as long as its items. Fill it with
 * [FloatingDockItem]s. [actions] follow the destinations after a line, as icon buttons like an app bar's: status that
 * belongs beside every screen rather than to one, such as sync's beside the side dock.
 */
@Composable
fun FloatingDock(
    modifier: Modifier = Modifier,
    placement: DockPlacement = DockPlacement.Bottom,
    actions: List<AppBar.Action> = emptyList(),
    content: @Composable DockScope.() -> Unit,
) {
    val edgeModifier = when (placement) {
        DockPlacement.Bottom ->
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                )
                .padding(horizontal = KatariTheme.spacing.l)
                .padding(bottom = DockMargin)
        // A dock has no sidebar form; in a sidebar's place it floats as at the side
        DockPlacement.Side, DockPlacement.Sidebar ->
            Modifier
                .fillMaxHeight()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                )
                .padding(vertical = KatariTheme.spacing.l)
                .padding(start = DockMargin)
    }
    Box(modifier = modifier.then(edgeModifier), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Surface(
            modifier = Modifier.testTag(FLOATING_DOCK_TEST_TAG),
            shape = KatariTheme.shapes.extraLarge,
            color = KatariTheme.colors.surfaceContainerHigh,
            contentColor = KatariTheme.colors.onSurface,
            shadowElevation = DockElevation,
        ) {
            OneTabStop {
                when (placement) {
                    DockPlacement.Bottom -> Row(
                        modifier = Modifier
                            .padding(DockPadding)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomDockScope(this).content()
                        if (actions.isNotEmpty()) {
                            VerticalDivider(Modifier.height(DockActionsDividerLength))
                            actions.forEach { ActionButton(it) }
                        }
                    }
                    DockPlacement.Side, DockPlacement.Sidebar -> Column(
                        modifier = Modifier
                            .padding(DockPadding)
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SideDockScope(this).content()
                        if (actions.isNotEmpty()) {
                            HorizontalDivider(Modifier.width(DockActionsDividerLength))
                            actions.forEach { ActionButton(it) }
                        }
                    }
                }
            }
        }
    }
}

/** How far a [Scaffold] keeps its content, FAB and snackbars from the edges a [FloatingDock] floats over. */
@Immutable
internal data class DockClearance(val bottom: Dp = 0.dp, val start: Dp = 0.dp) {
    companion object {
        val None = DockClearance()
    }
}

internal val LocalDockClearance = compositionLocalOf { DockClearance.None }

/**
 * The room the docks take in the window, which [LocalDockClearance] stops reporting inside a [Scaffold]'s content once
 * the Scaffold's padding has made room: for a window opened over the content, such as a side sheet, that opens beside
 * the dock rather than over it. None inside a window that covers the docks, such as a full-screen dialog.
 */
internal val LocalDockOnScreen = compositionLocalOf { DockClearance.None }

private fun DockClearance.withDock(placement: DockPlacement): DockClearance = when (placement) {
    DockPlacement.Bottom -> copy(bottom = BottomDockClearance)
    DockPlacement.Side -> copy(start = SideDockClearance)
    DockPlacement.Sidebar -> copy(start = SidebarWidth)
}

/**
 * Gives [content], one screen of a navigator shown inside a [FloatingDockHost], the room of the host's dock while the
 * host has one to show and the screen hides no docks (see [FullWindowContent]), and none otherwise, whatever the host
 * shows at the moment. While a transition swaps screens, the one leaving keeps its own layout as the dock comes or goes
 * for the one replacing it, so its lists don't reflow and lose their place. Used by the home side dock for the root
 * navigator's screens.
 *
 * @param shown whether this is the screen the host's dock is shown or hidden for, such as the navigator's top screen
 * while another leaves under it.
 */
@Composable
fun DockedScreen(shown: Boolean, content: @Composable () -> Unit) {
    val room = LocalDockHostRoom.current
    if (room == null) {
        content()
        return
    }
    val hideRequests = remember(room.screens) { DockHideRequests(outer = null) }
    DisposableEffect(room.screens, hideRequests, shown) {
        if (shown) room.screens.shown = hideRequests
        onDispose { if (room.screens.shown === hideRequests) room.screens.shown = null }
    }
    val docked = room.dockVisible && !hideRequests.hides(room.placement)
    CompositionLocalProvider(
        LocalDockClearance provides if (docked) room.docked else room.outer,
        LocalDockOnScreen provides if (docked) room.dockedOnScreen else room.outerOnScreen,
        LocalDockHideRequests provides hideRequests,
        content = content,
    )
}

/**
 * Gives [content], one of several screens kept side by side inside a [FloatingDockHost], what the host's dock leaves
 * it. Only the [open] one hides the dock; the others keep its room meanwhile, so they don't lay out anew as it comes
 * and goes.
 */
@Composable
internal fun DockedPage(open: Boolean, content: @Composable () -> Unit) {
    val room = LocalDockHostRoom.current
    val kept = room.takeUnless { open }
    CompositionLocalProvider(
        LocalDockHideRequests provides LocalDockHideRequests.current.takeIf { open },
        LocalDockClearance provides when {
            kept == null -> LocalDockClearance.current
            kept.dockVisible -> kept.docked
            else -> kept.outer
        },
        LocalDockOnScreen provides when {
            kept == null -> LocalDockOnScreen.current
            kept.dockVisible -> kept.dockedOnScreen
            else -> kept.outerOnScreen
        },
        content = content,
    )
}

/**
 * The room a [FloatingDockHost] leaves its content without its dock ([outer]) and beside it ([docked]), the same as
 * [LocalDockOnScreen] reports it, and whether it has a dock to show before its screens hide it.
 */
@Immutable
private data class DockHostRoom(
    val outer: DockClearance,
    val docked: DockClearance,
    val outerOnScreen: DockClearance,
    val dockedOnScreen: DockClearance,
    val dockVisible: Boolean,
    val placement: DockPlacement,
    val screens: DockHostScreens,
)

/** The [DockedScreen]s of a [FloatingDockHost]: [shown] holds the requests of the one its dock is shown or hidden for. */
@Stable
private class DockHostScreens {
    var shown by mutableStateOf<DockHideRequests?>(null)
}

private val LocalDockHostRoom = compositionLocalOf<DockHostRoom?> { null }

/** Ends the selections the screens beside a [FloatingDockHost]'s dock make way for, see [HideDocksForSelection]. */
internal val LocalEndDockSelections = staticCompositionLocalOf<() -> Unit> { {} }

// UI automation, such as the showcase capture scenes, finds the dock by this to keep what it taps out from under it.
private const val FLOATING_DOCK_TEST_TAG = "floating_dock"

internal val DockPadding = KatariSpacing.s
private val DockMargin = KatariSpacing.m
private val DockElevation = 6.dp
private val DockActionsDividerLength = KatariSpacing.xl

// The dock's footprint from its edge, plus a gap so content doesn't end flush against it.
private val BottomDockClearance: Dp = DockMargin + DockPadding * 2 + KatariSizes.touchTarget + KatariSpacing.s
private val SideDockClearance: Dp = DockMargin + DockPadding * 2 + SideDockItemWidth + KatariSpacing.s
