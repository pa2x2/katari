package app.katari.presentation.kit.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.dialog.DialogBackHandler
import app.katari.presentation.kit.dialog.OutsideTapArea
import app.katari.presentation.kit.feedback.ScreenSnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.layout.RowListMaxWidth
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.WrappedRowMinWidth
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.FoldHalf
import app.katari.presentation.kit.window.currentWindowLayout
import kotlinx.coroutines.launch

/**
 * How wide a sheet opened as a panel is in [room] for what its [ScreenFrame] holds: a column of rows keeps a row
 * column's width, so a summary or a list read straight down doesn't stretch, and a wide sheet does too where the rows
 * it wraps get only one column, rather than leaving a strip beside them. Covers and panes take the room.
 */
private fun ScreenFrame.panelWidth(room: Dp): Dp = when (this) {
    ScreenFrame.Rows -> minOf(room, RowListMaxWidth)
    ScreenFrame.Wide -> if (panelColumns(this, room) == 1) minOf(room, RowListMaxWidth) else room
    ScreenFrame.ListDetail, ScreenFrame.Covers, ScreenFrame.Window -> room
}

/** How many columns of rows a panel [width] wide holds for [frame]: a column of rows never wraps. */
private fun panelColumns(frame: ScreenFrame, width: Dp): Int =
    if (frame == ScreenFrame.Rows) 1 else ((width - PanelContentSides) / WrappedRowMinWidth).toInt().coerceAtLeast(1)

/**
 * A sheet opened as a panel in the middle of the room beside the dock ([dockStart] wide at the start edge), or of the
 * fold's [half]: as wide as [frame] asks, up to [widest], and as tall as its content, up to the window less a margin. It
 * fades in, and a close request ([enableImplicitDismiss], or [onBlockedDismiss] while that is off) fades it out before
 * [onDismissRequest]. The content learns how many columns of rows it holds through `LocalSheetColumns`.
 */
@Composable
internal fun SheetPanelLayout(
    half: FoldHalf?,
    dockStart: Dp,
    widest: Dp,
    frame: ScreenFrame,
    snackbarHostState: SnackbarHostState?,
    messagesHost: SnackbarHostState?,
    enableImplicitDismiss: Boolean,
    onBlockedDismiss: (() -> Unit)?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (columns: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                shown.animateTo(0f, tween(PANEL_CLOSE_MILLIS))
                onDismissRequest()
            }
        }
    }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(PANEL_OPEN_MILLIS)) }
    // Where implicit dismissal is off, what would have closed the panel asks it instead
    val closeRequest = if (enableImplicitDismiss) close else onBlockedDismiss
    val insets = WindowInsets.systemBars.union(WindowInsets.ime).union(WindowInsets.displayCutout)
    Box(modifier = Modifier.fillMaxSize()) {
        OutsideTapArea(enabled = closeRequest != null, onTap = { closeRequest?.invoke() })
        BoxWithConstraints(
            modifier = Modifier
                .inHalf(half)
                .windowInsetsPadding(insets)
                .padding(start = if (half == null) dockStart else 0.dp)
                .padding(
                    horizontal = PanelSideMargin,
                    vertical = if (currentWindowLayout().isShort) KatariTheme.spacing.s else PanelEndMargin,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val panelWidth = frame.panelWidth(room = minOf(widest, maxWidth))
            Surface(
                modifier = modifier
                    .widthIn(max = panelWidth)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = shown.value
                        val scale = PANEL_OPENING_SCALE + (1f - PANEL_OPENING_SCALE) * shown.value
                        scaleX = scale
                        scaleY = scale
                    },
                container = SurfaceContainer.High,
                shape = KatariTheme.shapes.extraLarge,
                content = {
                    DialogBackHandler(enabled = closeRequest != null && !closing, onBack = { closeRequest?.invoke() })
                    CompositionLocalProvider(LocalSheetClose provides closeRequest) {
                        // Content that scrolls stops short of the rounded bottom corners, which would clip its cards
                        Box(Modifier.padding(bottom = PanelBottomMargin), propagateMinConstraints = true) {
                            content(panelColumns(frame, panelWidth))
                        }
                    }
                },
            )
            ScreenSnackbarHost(
                own = snackbarHostState,
                messages = messagesHost,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

// Room kept around a panel, so the screen it opened over shows on every side. A short window, such as a phone's held
// sideways, keeps less above and below: typing there leaves a panel barely more height than a field needs.
private val PanelSideMargin = 48.dp
private val PanelEndMargin = 32.dp

/** The room a panel keeps under its content, as wide as a card's side margin; content adds to it only what it needs. */
internal val PanelBottomMargin: Dp get() = KatariTheme.spacing.m

// The rows' side insets inside a panel, which its columns share
private val PanelContentSides = 48.dp

private const val PANEL_OPENING_SCALE = 0.96f
private const val PANEL_OPEN_MILLIS = 200
private const val PANEL_CLOSE_MILLIS = 150
