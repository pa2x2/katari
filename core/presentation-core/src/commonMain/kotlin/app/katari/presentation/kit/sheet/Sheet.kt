package app.katari.presentation.kit.sheet

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.katari.presentation.kit.dialog.ApartFromDialog
import app.katari.presentation.kit.dialog.DialogBackHandler
import app.katari.presentation.kit.dialog.DialogDim
import app.katari.presentation.kit.dialog.DialogWindowDim
import app.katari.presentation.kit.dialog.OutsideTapArea
import app.katari.presentation.kit.dialog.kitDialogProperties
import app.katari.presentation.kit.feedback.LocalScreenMessages
import app.katari.presentation.kit.feedback.ScreenSnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.claimScreenMessages
import app.katari.presentation.kit.feedback.rememberScreenMessagesFor
import app.katari.presentation.kit.layout.ApartFromScreen
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.list.ProvideRowDensity
import app.katari.presentation.kit.list.RowDensity
import app.katari.presentation.kit.navigation.LocalDockOnScreen
import app.katari.presentation.kit.pager.LocalScreenOpen
import app.katari.presentation.kit.pointer.onWheelScrollEnd
import app.katari.presentation.kit.shortcut.KeyboardShortcutLayer
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.FoldHalf
import app.katari.presentation.kit.window.LocalLastPress
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.presentation.kit.window.rememberFoldHalf
import app.katari.presentation.kit.window.surfaceWidths
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The app's sheet. In a compact window it slides up from the bottom and is dismissed by dragging it down, its content
 * capped in width; in a medium window it is a full-height panel at the side of the window it was opened from (see
 * [sheetEdge]), beside the dock on the dock's side, dismissed by dragging it back. From an expanded window on it opens
 * as a panel in the middle of the room beside the dock, as tall as its content, and [frame] says how wide that panel
 * may grow for what the sheet holds, as a screen's frame does: `Rows` (the default) keeps one column of rows, while
 * `Wide`, `Covers` and `ListDetail` give it up to the panel's widest, where row groups and the lists of [RowList] wrap
 * their rows into as many columns as fit, a [SheetSplitList] sets its two parts side by side, and cards, covers and
 * panes take the width. While a vertical fold is half-open it stays within one half (see [rememberFoldHalf]). Its
 * content is laid out at compact row density and starts with a [SheetHeader], or is a [TabbedSheet] with its tabs
 * there. A side sheet's or panel's title row ([SheetHeader], a [TabbedSheet]'s tabs) ends with a close button.
 * [enableImplicitDismiss] false keeps it open on drags, outside taps and back, and leaves out the close button, such as
 * while a form has edits. [onBlockedDismiss] then runs on an outside tap, back and the close button, which it keeps,
 * such as to ask whether to discard the edits. [capHeight] stops a long list at most of the window's height so the
 * content behind stays visible. [backdrop] says whether the screen behind is dimmed. The sheet is its own window, so
 * messages about changes made in it show over it: the snackbars the caller makes in [snackbarHostState] and the sheet's
 * ScreenMessages, one at a time as on a Scaffold. A ScreenMessages message still up when the sheet closes moves to the
 * screen behind, such as "Feed removed" with its Undo, so its action must not need the sheet.
 */
@Composable
fun Sheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    frame: ScreenFrame = ScreenFrame.Rows,
    enableImplicitDismiss: Boolean = true,
    onBlockedDismiss: (() -> Unit)? = null,
    capHeight: Boolean = false,
    backdrop: SheetBackdrop = SheetBackdrop.Dimmed,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) {
    Sheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        frame = frame,
        enableImplicitDismiss = enableImplicitDismiss,
        onBlockedDismiss = onBlockedDismiss,
        capHeight = capHeight,
        backdrop = backdrop,
        snackbarHostState = snackbarHostState,
        opensHalfway = false,
        content = content,
    )
}

/**
 * A [Sheet] that, with [opensHalfway], opens from the bottom at half the window's height when its content is taller,
 * so what it changes stays in view above it; dragging it or scrolling its content up shows the rest. A side sheet
 * or panel opens in full.
 */
@Composable
internal fun Sheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    frame: ScreenFrame,
    enableImplicitDismiss: Boolean,
    capHeight: Boolean,
    backdrop: SheetBackdrop,
    snackbarHostState: SnackbarHostState?,
    opensHalfway: Boolean,
    onBlockedDismiss: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (!LocalScreenOpen.current) return
    val window = currentWindowLayout()
    val half = rememberFoldHalf()
    val lastPress = LocalLastPress.current
    val density = LocalDensity.current
    // Saved, so a sheet left open under a screen opened from it comes back on its side, not the side of the press that
    // went back
    val edge = rememberSaveable(window.usesSideNavigation, half) {
        sheetEdge(
            sideSheets = window.usesSideNavigation,
            half = half,
            windowWidth = window.size.width,
            pressX = lastPress?.openingPositionInWindow?.let { with(density) { it.x.toDp() } },
        )
    }
    val panel = window.width >= WindowWidth.Expanded
    val dockRoom = dockRoomBeside(edge)
    val dockStart = LocalDockOnScreen.current.start
    val widths = window.surfaceWidths
    val messages = rememberScreenMessagesFor(remember { SnackbarHostState() })
    val messagesHost = claimScreenMessages(messages)
    DisposableEffect(messages) { onDispose { messages.handOver() } }
    val dim = when {
        backdrop == SheetBackdrop.Clear -> DialogDim.None
        // A bottom sheet covers most of what it acts on, so its dim hides little
        backdrop == SheetBackdrop.Light && (panel || edge != SheetEdge.Bottom) -> DialogDim.Light
        else -> DialogDim.Full
    }
    val sheetContent: @Composable (form: SheetForm, columns: Int) -> Unit = { form, columns ->
        // The sheet is a window over the floating dock and the screen, so a Scaffold or list in it has nothing to clear
        ApartFromScreen {
            ApartFromDialog {
                CompositionLocalProvider(
                    LocalRowGroupContainer provides SurfaceContainer.Highest,
                    LocalScreenMessages provides messages,
                    LocalSheetForm provides form,
                    LocalSheetColumns provides columns,
                ) {
                    KeyboardShortcutLayer {
                        ProvideRowDensity(RowDensity.Compact, content)
                    }
                }
            }
        }
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        // The sheet owns window insets, including the IME. Letting the platform fit them would leave the keyboard to
        // pan the window based on where the focused field was when it appeared, which misplaces sheets that request
        // text focus while still sliding in.
        properties = kitDialogProperties(fitsSystemWindows = false, dim = dim),
    ) {
        DialogWindowDim(dim)
        if (panel) {
            SheetPanelLayout(
                half = half,
                dockStart = dockStart,
                widest = widths.panel,
                frame = frame,
                snackbarHostState = snackbarHostState,
                messagesHost = messagesHost,
                enableImplicitDismiss = enableImplicitDismiss,
                onBlockedDismiss = onBlockedDismiss,
                onDismissRequest = onDismissRequest,
                modifier = modifier,
            ) { columns ->
                sheetContent(SheetForm.Panel, columns)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                SheetLayout(
                    edge = edge,
                    half = half,
                    dockRoom = dockRoom,
                    sideWidth = widths.sideSheet,
                    bottomMaxWidth = widths.bottomSheet,
                    snackbarHostState = snackbarHostState,
                    messagesHost = messagesHost,
                    enableImplicitDismiss = enableImplicitDismiss,
                    onBlockedDismiss = onBlockedDismiss,
                    opensHalfway = opensHalfway && edge == SheetEdge.Bottom,
                    onDismissRequest = onDismissRequest,
                    modifier = if (capHeight && edge == SheetEdge.Bottom) {
                        modifier.heightIn(max = maxHeight * SHEET_CAPPED_HEIGHT_FRACTION)
                    } else {
                        modifier
                    },
                ) {
                    sheetContent(if (edge == SheetEdge.Bottom) SheetForm.Bottom else SheetForm.Side, 1)
                }
            }
        }
    }
}

/** What a [Sheet], or a viewer's side panel, does to the screen behind it. */
enum class SheetBackdrop {
    /** Dimmed, setting the sheet apart from what it covers. */
    Dimmed,

    /**
     * Lightly dimmed beside a side sheet, for a sheet whose changes apply at once to what it covers, such as a list's
     * filters, so the list stays readable; dimmed in full under a bottom sheet, which covers most of it anyway.
     */
    Light,

    /** Left as it is, for a sheet whose changes show behind it as they are made, such as a reader's appearance. */
    Clear,
}

/**
 * How many columns of rows the sheet around the content holds: as many as fit in a panel whose frame lays rows out in
 * columns, where row groups wrap their rows into them; 1 elsewhere, and inside anything that keeps its rows to one
 * column, such as a part of a [SheetSplitList] or a dialog opened from the sheet.
 */
internal val LocalSheetColumns = staticCompositionLocalOf { 1 }

/** The form an open sheet's content is shown in, for the parts that differ, such as a side sheet's close button. */
internal enum class SheetForm { Bottom, Side, Panel, Popover }

/** The form of the sheet or [Popover] around the content, or null outside one. */
internal val LocalSheetForm = staticCompositionLocalOf<SheetForm?> { null }

/** The window edge a sheet slides in from and is dragged back to, as seen on screen whatever the layout direction. */
internal enum class SheetEdge { Bottom, Left, Right }

/**
 * Where a sheet opens: from the bottom without [sideSheets]; otherwise at the side of the window, or of the fold's
 * [half], that the press opening it landed in ([pressX], null when it was opened from the keyboard or by nothing the
 * user pressed), so the pointer or hand that opened it doesn't cross the window to reach it. With no press it opens at
 * the right edge.
 */
internal fun sheetEdge(sideSheets: Boolean, half: FoldHalf?, windowWidth: Dp, pressX: Dp?): SheetEdge {
    if (!sideSheets) return SheetEdge.Bottom
    val left = half?.left ?: 0.dp
    val right = half?.right ?: windowWidth
    return if (pressX != null && pressX < (left + right) / 2) SheetEdge.Left else SheetEdge.Right
}

/** The room the side dock takes at [edge], so a sheet there opens beside the dock rather than over it. */
@Composable
private fun dockRoomBeside(edge: SheetEdge): Dp {
    val dockStart = LocalDockOnScreen.current.start
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return when (edge) {
        SheetEdge.Left -> if (rtl) 0.dp else dockStart
        SheetEdge.Right -> if (rtl) dockStart else 0.dp
        SheetEdge.Bottom -> 0.dp
    }
}

@Composable
private fun SheetLayout(
    edge: SheetEdge,
    half: FoldHalf?,
    dockRoom: Dp,
    sideWidth: Dp,
    bottomMaxWidth: Dp,
    snackbarHostState: SnackbarHostState?,
    messagesHost: SnackbarHostState?,
    enableImplicitDismiss: Boolean,
    onBlockedDismiss: (() -> Unit)?,
    opensHalfway: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val anchoredDraggableState = rememberSaveable(saver = AnchoredDraggableState.Saver()) {
        AnchoredDraggableState(initialValue = SHEET_HIDDEN)
    }
    // The window's extent along the edge the sheet slides from, and the sheet's own height, which place its anchors
    var windowExtent by remember { mutableIntStateOf(0) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    fun updateAnchors() {
        // The sheet can be measured before the window. Anchors placed then would put closed at the top, where the
        // sheet would settle open before it slid up, and never halfway.
        if (windowExtent == 0) return
        val halfwayOffset = (sheetHeight - windowExtent / 2).takeIf { opensHalfway && it > 0 }
        anchoredDraggableState.updateAnchors(
            DraggableAnchors {
                SHEET_OPEN at 0f
                halfwayOffset?.let { SHEET_HALFWAY at it.toFloat() }
                SHEET_HIDDEN at windowExtent.toFloat()
            },
        )
    }
    val flingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = anchoredDraggableState,
        positionalThreshold = { _: Float -> with(density) { SheetDismissThreshold.toPx() } },
        animationSpec = sheetAnimationSpec,
    )
    val internalOnDismissRequest: () -> Unit = {
        if (anchoredDraggableState.settledValue != SHEET_HIDDEN) {
            scope.launch { anchoredDraggableState.animateTo(SHEET_HIDDEN) }
        }
    }
    // Where implicit dismissal is off, what would have closed the sheet asks it instead
    val closeRequest = if (enableImplicitDismiss) internalOnDismissRequest else onBlockedDismiss
    val insets = WindowInsets.systemBars.union(WindowInsets.ime)
    Box(modifier = Modifier.fillMaxSize()) {
        OutsideTapArea(enabled = closeRequest != null, onTap = { closeRequest?.invoke() })
        Box(
            modifier = Modifier
                .inHalf(half)
                .onSizeChanged {
                    windowExtent = if (edge == SheetEdge.Bottom) it.height else it.width
                    updateAnchors()
                },
            contentAlignment = when (edge) {
                SheetEdge.Bottom -> Alignment.BottomCenter
                SheetEdge.Left -> AbsoluteAlignment.CenterLeft
                SheetEdge.Right -> AbsoluteAlignment.CenterRight
            },
        ) {
            val formModifier = when (edge) {
                SheetEdge.Bottom -> Modifier.widthIn(max = bottomMaxWidth)
                SheetEdge.Left, SheetEdge.Right ->
                    Modifier
                        .fillMaxHeight()
                        .absolutePadding(
                            left = if (edge == SheetEdge.Left) dockRoom else 0.dp,
                            right = if (edge == SheetEdge.Right) dockRoom else 0.dp,
                        )
                        .width(minOf(sideWidth, half?.width ?: sideWidth))
                        .windowInsetsPadding(insets.union(WindowInsets.displayCutout))
                        .padding(KatariTheme.spacing.m)
            }
            Surface(
                modifier = formModifier
                    .then(modifier)
                    .onSizeChanged {
                        sheetHeight = it.height
                        updateAnchors()
                    }
                    // The insets and the offset come before anything that takes input: the room they leave above and
                    // below the sheet is outside it, where a tap closes it
                    .then(if (edge == SheetEdge.Bottom) Modifier.windowInsetsPadding(insets) else Modifier)
                    .offset {
                        val offset = anchoredDraggableState.offset.takeIf { it.isFinite() }?.roundToInt() ?: 0
                        when (edge) {
                            SheetEdge.Bottom -> IntOffset(0, offset)
                            SheetEdge.Left -> IntOffset(-offset, 0)
                            SheetEdge.Right -> IntOffset(offset, 0)
                        }
                    }
                    .then(
                        if (enableImplicitDismiss && edge == SheetEdge.Bottom) {
                            Modifier
                                .onWheelScrollEnd { anchoredDraggableState.settle(sheetAnimationSpec) }
                                .nestedScroll(
                                    remember(anchoredDraggableState) {
                                        anchoredDraggableState.preUpPostDownNestedScrollConnection {
                                            scope.launch { anchoredDraggableState.settle(sheetAnimationSpec) }
                                        }
                                    },
                                )
                        } else {
                            Modifier
                        },
                    )
                    .anchoredDraggable(
                        state = anchoredDraggableState,
                        orientation = if (edge == SheetEdge.Bottom) Orientation.Vertical else Orientation.Horizontal,
                        enabled = enableImplicitDismiss,
                        reverseDirection = edge == SheetEdge.Left,
                        flingBehavior = flingBehavior,
                    ),
                container = SurfaceContainer.High,
                shape = KatariTheme.shapes.extraLarge,
                content = {
                    DialogBackHandler(
                        enabled = closeRequest != null && anchoredDraggableState.targetValue != SHEET_HIDDEN,
                        onBack = { closeRequest?.invoke() },
                    )
                    CompositionLocalProvider(
                        LocalSheetClose provides closeRequest.takeIf { edge != SheetEdge.Bottom },
                        content = content,
                    )
                },
            )
            ScreenSnackbarHost(
                own = snackbarHostState,
                messages = messagesHost,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(insets),
            )
        }

        LaunchedEffect(anchoredDraggableState) {
            scope.launch {
                // Opened anew, not restored open after the window changed. Its anchors need both sizes measured.
                snapshotFlow { windowExtent > 0 && sheetHeight > 0 }.first { it }
                if (anchoredDraggableState.settledValue == SHEET_HIDDEN) {
                    val opening =
                        SHEET_HALFWAY.takeIf { anchoredDraggableState.anchors.hasPositionFor(it) } ?: SHEET_OPEN
                    anchoredDraggableState.animateTo(opening)
                }
            }
            snapshotFlow { anchoredDraggableState.settledValue }
                .drop(1)
                .filter { it == SHEET_HIDDEN }
                .collectLatest {
                    onDismissRequest()
                }
        }
    }
}

/** Confines a window-wide surface to [half] of a half-open fold, or lets it fill the window. */
internal fun Modifier.inHalf(half: FoldHalf?): Modifier = if (half == null) {
    fillMaxSize()
} else {
    fillMaxHeight()
        .absoluteOffset(x = half.left)
        .width(half.width)
}

private fun <T> AnchoredDraggableState<T>.preUpPostDownNestedScrollConnection(
    onFling: (velocity: Float) -> Unit,
) = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val delta = available.toFloat()
        return if (delta < 0 && source == NestedScrollSource.UserInput) {
            dispatchRawDelta(delta).toOffset()
        } else {
            Offset.Zero
        }
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        return if (source == NestedScrollSource.UserInput) {
            dispatchRawDelta(available.toFloat()).toOffset()
        } else {
            Offset.Zero
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val toFling = available.toFloat()
        return if (toFling < 0 && offset > anchors.minPosition()) {
            onFling(toFling)
            // since we go to the anchor with tween settling, consume all for the best UX
            available
        } else {
            Velocity.Zero
        }
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        onFling(available.toFloat())
        return if (targetValue != settledValue) {
            available
        } else {
            Velocity.Zero
        }
    }

    private fun Float.toOffset(): Offset = Offset(0f, this)

    @JvmName("velocityToFloat")
    private fun Velocity.toFloat() = this.y

    @JvmName("offsetToFloat")
    private fun Offset.toFloat(): Float = this.y
}

private val sheetAnimationSpec = tween<Float>(durationMillis = 350)

// The anchors a sheet settles at: fully open, closed, and halfway up for a sheet that opens halfway
private const val SHEET_OPEN = 0
private const val SHEET_HIDDEN = 1
private const val SHEET_HALFWAY = 2

/** How far a sheet must be dragged down before letting go dismisses it. */
private val SheetDismissThreshold = 56.dp

private const val SHEET_CAPPED_HEIGHT_FRACTION = 0.85f
