/*
 * Copyright 2021 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:Suppress("KDocUnresolvedReference")

package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.MutableWindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.onConsumedWindowInsetsChanged
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMaxBy
import app.katari.presentation.kit.feedback.LocalSnackbarShowing
import app.katari.presentation.kit.feedback.ScreenSnackbarHost
import app.katari.presentation.kit.feedback.ScreenSnackbars
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.claimScreenMessages
import app.katari.presentation.kit.layout.ContentSides
import app.katari.presentation.kit.layout.FrameMargins
import app.katari.presentation.kit.layout.LocalContentSides
import app.katari.presentation.kit.layout.LocalScreenFrameMargin
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.width
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.WindowLayout
import app.katari.presentation.kit.window.currentWindowLayout
import kotlin.math.max

/**
 * <a href="https://material.io/design/layout/understanding-layout.html" class="external" target="_blank">Material Design layout</a>.
 *
 * Scaffold implements the basic material design visual layout structure.
 *
 * This component provides API to put together several material components to construct your
 * screen, by ensuring proper layout strategy for them and collecting necessary data so these
 * components will work together correctly.
 *
 * Simple example of a Scaffold with [SmallTopAppBar], [FloatingActionButton]:
 *
 * @sample androidx.compose.material3.samples.SimpleScaffoldWithTopBar
 *
 * To show a [Snackbar], use [SnackbarHostState.showSnackbar].
 *
 * @sample androidx.compose.material3.samples.ScaffoldWithSimpleSnackbar
 *
 * Tachiyomi changes:
 * * Pass scroll behavior to top bar by default
 * * Also take account of fab height when providing inner padding
 * * Fixes for fab and snackbar horizontal placements when [contentWindowInsets] is used
 * * Handle consumed window insets
 * * Keep content, FAB and snackbars clear of a [FloatingDock] laid over the scaffold
 * * Centre the content, top bar contents and FAB in the [ScreenFrame]
 *
 * @param modifier the [Modifier] to be applied to this scaffold
 * @param topBar top app bar of the screen, typically a [SmallTopAppBar]
 * @param bottomBar bottom bar of the screen, typically a [NavigationBar]
 * @param snackbarHostState snackbars the screen makes itself, such as ones with an action, shown above the FAB. The
 * first scaffold of a screen also shows the screen's ScreenMessages there, one snackbar at a time: a message waits
 * behind a snackbar of the screen's that closes on its own, and a never-ending one steps aside for it.
 * @param floatingActionButton Main action button of the screen, typically a [FloatingActionButton]
 * @param container what the screen is filled with; [SurfaceContainer.None] for a scaffold laid over other content.
 * @param frame how wide the screen's content may grow. The frame is centred beside the dock: the bars' contents, the
 * kit layouts holding the content and the FAB line up with it.
 * @param actions the screen's main actions, the main one last: in a bar at the bottom, side by side or stacked when a
 * label doesn't fit, and at the end of the kit's [AppBar] in a short window, where a bottom bar would take too much of
 * the height. A screen with actions has no [bottomBar] of its own.
 * @param contentWindowInsets window insets to be passed to content slot via PaddingValues params.
 * Scaffold will take the insets into account from the top/bottom only if the topBar/ bottomBar
 * are not present, as the scaffold expect topBar/bottomBar to handle insets instead
 * @param content content of the screen. The lambda receives the [PaddingValues] that keep it clear of the top and
 * bottom bars, to apply via [Modifier.padding] or pass on as a list's content padding. The room on the sides (system
 * bars, cutout, the side dock and the frame's margins) is not in it: the kit's layouts, such as `RowList`, `CardFlow`,
 * `CoverGrid`, `TwoPanes` and `FramedContent`, apply it themselves, so a screen can't drop it. A `Scaffold` in the
 * content takes over whatever of it nothing has applied yet.
 */
@Composable
fun Scaffold(
    modifier: Modifier = Modifier,
    topBarScrollBehavior: AppBarScrollBehavior = rememberAppBarScrollBehavior(),
    topBar: @Composable (AppBarScrollBehavior) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    floatingActionButton: @Composable () -> Unit = {},
    container: SurfaceContainer = SurfaceContainer.Background,
    frame: ScreenFrame = ScreenFrame.Rows,
    actions: List<ScreenAction> = emptyList(),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    val window = currentWindowLayout()
    val actionsInAppBar = window.isShort
    val (fill, contentColor) = container.colors(KatariTheme.colors)
    // Tachiyomi: Handle consumed window insets
    val remainingWindowInsets = remember { MutableWindowInsets() }
    androidx.compose.material3.Surface(
        modifier = Modifier
            .appBarFollowsWheel(topBarScrollBehavior)
            .nestedScroll(topBarScrollBehavior.nestedScrollConnection)
            .onConsumedWindowInsetsChanged {
                remainingWindowInsets.insets = contentWindowInsets.exclude(
                    it,
                )
            }
            .then(modifier),
        color = fill,
        contentColor = contentColor,
    ) {
        val screenMessagesHost = claimScreenMessages()
        val snackbars = remember(snackbarHostState, screenMessagesHost) {
            ScreenSnackbars(own = snackbarHostState, messages = screenMessagesHost)
        }
        CompositionLocalProvider(LocalAppBarScrollBehavior provides topBarScrollBehavior) {
            ScaffoldLayout(
                dockClearance = LocalDockClearance.current,
                outerSides = LocalContentSides.current,
                frame = frame,
                window = window,
                fabPosition = FabPosition.End,
                topBar = {
                    CompositionLocalProvider(
                        LocalScreenActions provides if (actionsInAppBar) actions else emptyList(),
                    ) {
                        topBar(topBarScrollBehavior)
                    }
                },
                bottomBar = if (actions.isEmpty() || actionsInAppBar) {
                    bottomBar
                } else {
                    { BottomActionBar { ActionButtons(actions, Modifier.weight(1f)) } }
                },
                content = { padding ->
                    // A screen lists its main action last
                    CompositionLocalProvider(LocalScreenMainAction provides actions.lastOrNull()) { content(padding) }
                },
                snackbar = { ScreenSnackbarHost(snackbars) },
                contentWindowInsets = remainingWindowInsets,
                fab = {
                    CompositionLocalProvider(LocalSnackbarShowing provides { snackbars.isShowing }) {
                        floatingActionButton()
                    }
                },
            )
        }
    }
}

/**
 * Layout for a [Scaffold]'s content.
 *
 * @param outerSides the side room of a screen this scaffold is nested in that nothing has applied yet, which it keeps
 * clear of as if the content around it had been padded by it

 * @param fabPosition [FabPosition] for the FAB (if present)
 * @param topBar the content to place at the top of the [Scaffold], typically a [SmallTopAppBar]
 * @param content the main 'body' of the [Scaffold]
 * @param snackbar the [Snackbar] displayed on top of the [content]
 * @param fab the [FloatingActionButton] displayed on top of the [content], below the [snackbar]
 * and above the [bottomBar]
 * @param bottomBar the content to place at the bottom of the [Scaffold], on top of the
 * [content], typically a [NavigationBar].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScaffoldLayout(
    dockClearance: DockClearance,
    outerSides: ContentSides,
    frame: ScreenFrame,
    window: WindowLayout,
    fabPosition: FabPosition,
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
    snackbar: @Composable () -> Unit,
    fab: @Composable () -> Unit,
    contentWindowInsets: WindowInsets,
    bottomBar: @Composable () -> Unit,
) {
    SubcomposeLayout { constraints ->
        val layoutWidth = constraints.maxWidth
        val layoutHeight = constraints.maxHeight

        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)

        layout(layoutWidth, layoutHeight) {
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val windowLeft = contentWindowInsets.getLeft(this@SubcomposeLayout, layoutDirection)
            val windowRight = contentWindowInsets.getRight(this@SubcomposeLayout, layoutDirection)
            // The system bars and cutout are kept clear of once: the outer room already holds as much of them as it
            // applies, as the insets a padded parent consumes
            val insetStart = max((if (isLtr) windowLeft else windowRight).toDp(), outerSides.insetStart)
            val insetEnd = max((if (isLtr) windowRight else windowLeft).toDp(), outerSides.insetEnd)
            val roomStart = outerSides.start + insetStart - outerSides.insetStart + dockClearance.start
            val roomEnd = outerSides.end + insetEnd - outerSides.insetEnd
            val leftInset = (if (isLtr) roomStart else roomEnd).roundToPx()
            val rightInset = (if (isLtr) roomEnd else roomStart).roundToPx()
            val bottomInset = contentWindowInsets.getBottom(this@SubcomposeLayout) + dockClearance.bottom.roundToPx()

            // Tachiyomi: layoutWidth after horizontal insets
            val insetLayoutWidth = layoutWidth - leftInset - rightInset
            val frameMargin = ((insetLayoutWidth.toDp() - frame.width(window, insetLayoutWidth.toDp())) / 2)
                .coerceAtLeast(0.dp)
            val frameMarginPx = frameMargin.roundToPx()

            // The kit's app bar and bottom bar keep their own contents clear of the bars, cutout and side dock and
            // inside the frame while their containers run under them
            val topBarMargins = FrameMargins(
                start = outerSides.start - outerSides.insetStart + frameMargin,
                end = outerSides.end - outerSides.insetEnd + frameMargin,
            )
            val topBarPlaceables = subcompose(ScaffoldLayoutContent.TopBar) {
                CompositionLocalProvider(LocalScreenFrameMargin provides topBarMargins, content = topBar)
            }.fastMap {
                it.measure(looseConstraints)
            }

            val topBarHeight = topBarPlaceables.fastMaxBy { it.height }?.height ?: 0

            val snackbarPlaceables = subcompose(ScaffoldLayoutContent.Snackbar, snackbar).fastMap {
                it.measure(looseConstraints)
            }

            val snackbarHeight = snackbarPlaceables.fastMaxBy { it.height }?.height ?: 0
            val snackbarWidth = snackbarPlaceables.fastMaxBy { it.width }?.width ?: 0

            // Tachiyomi: Calculate insets for snackbar placement offset
            val snackbarLeft = if (snackbarPlaceables.isNotEmpty()) {
                (insetLayoutWidth - snackbarWidth) / 2 + leftInset
            } else {
                0
            }

            // Measured in the room it is placed in, so a FAB slot that grows wide, such as one holding a note above
            // the button, stays inside the frame instead of running past the start edge
            val fabMaxWidth = (insetLayoutWidth - 2 * (frameMarginPx + FabSpacing.roundToPx())).coerceAtLeast(0)
            val fabPlaceables =
                subcompose(ScaffoldLayoutContent.Fab, fab).fastMap { measurable ->
                    measurable.measure(looseConstraints.copy(maxWidth = fabMaxWidth))
                }

            val fabWidth = fabPlaceables.fastMaxBy { it.width }?.width ?: 0
            val fabHeight = fabPlaceables.fastMaxBy { it.height }?.height ?: 0

            val fabPlacement = if (fabPlaceables.isNotEmpty() && fabWidth != 0 && fabHeight != 0) {
                // FAB distance from the left of the layout, taking into account LTR / RTL
                // Tachiyomi: Calculate insets for fab placement offset
                val fabLeftOffset = if (fabPosition == FabPosition.End) {
                    if (layoutDirection == LayoutDirection.Ltr) {
                        layoutWidth - FabSpacing.roundToPx() - fabWidth - rightInset - frameMarginPx
                    } else {
                        FabSpacing.roundToPx() + leftInset + frameMarginPx
                    }
                } else {
                    leftInset + ((insetLayoutWidth - fabWidth) / 2)
                }

                FabPlacement(
                    left = fabLeftOffset,
                    width = fabWidth,
                    height = fabHeight,
                )
            } else {
                null
            }

            val bottomBarPlaceables = subcompose(ScaffoldLayoutContent.BottomBar) {
                CompositionLocalProvider(LocalScreenFrameMargin provides topBarMargins, content = bottomBar)
            }.fastMap { it.measure(looseConstraints) }

            val bottomBarHeight = bottomBarPlaceables
                .fastMaxBy { it.height }
                ?.height
                ?.takeIf { it != 0 }
            val fabOffsetFromBottom = fabPlacement?.let {
                max(bottomBarHeight ?: 0, bottomInset) + it.height + FabSpacing.roundToPx()
            }

            val snackbarOffsetFromBottom = if (snackbarHeight != 0) {
                snackbarHeight + (fabOffsetFromBottom ?: max(bottomBarHeight ?: 0, bottomInset))
            } else {
                0
            }

            val bodyContentPlaceables = subcompose(ScaffoldLayoutContent.MainContent) {
                val insets = contentWindowInsets.asPaddingValues(this@SubcomposeLayout)
                val fabOffsetDp = fabOffsetFromBottom?.toDp() ?: 0.dp
                val bottomBarHeightPx = bottomBarHeight ?: 0
                val innerPadding = PaddingValues(
                    top = if (topBarPlaceables.isEmpty()) {
                        insets.calculateTopPadding()
                    } else {
                        topBarHeight.toDp()
                    },
                    // Tachiyomi: Also take account of fab height when providing inner padding
                    bottom = if (bottomBarPlaceables.isEmpty() || bottomBarHeightPx == 0) {
                        max(insets.calculateBottomPadding() + dockClearance.bottom, fabOffsetDp)
                    } else {
                        max(bottomBarHeightPx.toDp(), fabOffsetDp)
                    },
                )
                val sides = ContentSides(
                    start = roomStart + frameMargin,
                    end = roomEnd + frameMargin,
                    insetStart = insetStart,
                    insetEnd = insetEnd,
                    frameMargin = outerSides.frameMargin + frameMargin,
                )
                // The side room holds the dock's, so scaffolds nested in the content mustn't clear the dock again
                CompositionLocalProvider(
                    LocalDockClearance provides DockClearance.None,
                    LocalContentSides provides sides,
                ) {
                    content(innerPadding)
                }
            }.fastMap { it.measure(looseConstraints) }

            // Placing to control drawing order to match default elevation of each placeable

            bodyContentPlaceables.fastForEach {
                it.place(0, 0)
            }
            topBarPlaceables.fastForEach {
                it.place(0, 0)
            }
            snackbarPlaceables.fastForEach {
                it.place(
                    snackbarLeft,
                    layoutHeight - snackbarOffsetFromBottom,
                )
            }
            // The bottom bar is always at the bottom of the layout
            bottomBarPlaceables.fastForEach {
                it.place(0, layoutHeight - (bottomBarHeight ?: 0))
            }
            // Explicitly not using placeRelative here as `leftOffset` already accounts for RTL
            fabPlaceables.fastForEach {
                it.place(fabPlacement?.left ?: 0, layoutHeight - (fabOffsetFromBottom ?: 0))
            }
        }
    }
}

/**
 * The possible positions for a [FloatingActionButton] attached to a [Scaffold].
 */
@JvmInline
internal value class FabPosition internal constructor(private val value: Int) {
    companion object {
        /**
         * Position FAB at the bottom of the screen in the center, above the [NavigationBar] (if it
         * exists)
         */
        val Center = FabPosition(0)

        /**
         * Position FAB at the bottom of the screen at the end, above the [NavigationBar] (if it
         * exists)
         */
        val End = FabPosition(1)
    }

    override fun toString(): String {
        return when (this) {
            Center -> "FabPosition.Center"
            else -> "FabPosition.End"
        }
    }
}

/**
 * Placement information for a [FloatingActionButton] inside a [Scaffold].
 *
 * @property left the FAB's offset from the left edge of the bottom bar, already adjusted for RTL
 * support
 * @property width the width of the FAB
 * @property height the height of the FAB
 */
@Immutable
internal class FabPlacement(
    val left: Int,
    val width: Int,
    val height: Int,
)

// FAB spacing above the bottom bar / bottom of the Scaffold
private val FabSpacing = 16.dp

private enum class ScaffoldLayoutContent { TopBar, MainContent, Snackbar, Fab, BottomBar }
