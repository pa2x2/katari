package app.katari.presentation.kit.gesture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.focus.FocusRoot
import app.katari.presentation.kit.focus.LocalFocusRoot
import app.katari.presentation.kit.focus.focusPlace
import app.katari.presentation.kit.shortcut.KeyPress
import app.katari.presentation.kit.theme.KatariTheme

/** What a [RemotePointerArea]'s pointer does to the content under it. Positions are in pixels from its top left. */
interface RemotePointerTarget {
    /** Whether the content has nothing more above, so Up at its top edge leaves for the controls over it. */
    val isAtTop: Boolean

    /** OK went down or up at [at], or was let go with nothing to press as the keys went elsewhere. */
    fun press(step: RemotePress, at: Offset)

    /** The pointer moved to [at] with OK held, which drags. */
    fun drag(at: Offset)

    /** Scrolls what is under [at] by [by], towards more of it to the right and below. */
    fun scroll(at: Offset, by: Offset)
}

enum class RemotePress { Down, Up, Cancel }

/**
 * A mouse pointer a TV remote's arrows move over [content] that only takes touches, such as a web page: OK clicks what
 * is under it through [target], the edges scroll, and Up at the very top goes on to the controls above. It has the keys
 * from when it shows, and is hidden while they are elsewhere. Content of Compose's own needs none, as focus moves
 * through its controls.
 */
@Composable
fun RemotePointerArea(
    target: RemotePointerTarget,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val root = LocalFocusRoot.current
    val pointer = remember(target, density, root) { RemotePointer(target, density, root) }
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        // Focus only goes to what has been placed
        withFrameNanos {}
        requester.requestFocus()
    }
    pointer.MovingEffect()
    Box(
        modifier = modifier
            .onSizeChanged { pointer.size = it }
            .onFocusChanged { pointer.onFocusChange(it.hasFocus) }
            // Ahead of the content, which takes the keys itself once a click put focus on a field in it
            .onPreviewKeyEvent(pointer::onKey)
            .focusPlace(FocusPlaceKind.Control)
            .focusRequester(requester)
            .focusable(),
    ) {
        content()
        if (pointer.shown) PointerArrow(pointer)
    }
}

private class RemotePointer(
    private val target: RemotePointerTarget,
    private val density: Density,
    private val root: FocusRoot?,
) {
    var shown by mutableStateOf(false)
        private set

    /** Null until it was moved, while it is in the middle. */
    private var movedTo by mutableStateOf<Offset?>(null)
    var size by mutableStateOf(IntSize.Zero)
    val position: Offset get() = (movedTo ?: size.toSize().let { Offset(it.width / 2, it.height / 2) }).within()

    /** The arrow held down. */
    private var direction by mutableStateOf<Key?>(null)
    var pressed by mutableStateOf(false)
        private set

    fun onFocusChange(hasFocus: Boolean) {
        shown = hasFocus
        if (hasFocus) return
        direction = null
        if (pressed) {
            pressed = false
            target.press(RemotePress.Cancel, position)
        }
    }

    fun onKey(event: KeyEvent): Boolean = when (event.key) {
        Key.DirectionLeft, Key.DirectionUp, Key.DirectionRight, Key.DirectionDown -> {
            onArrow(event.key, down = event.type == KeyEventType.KeyDown)
            true
        }
        // Not Enter, which a keyboard sends to a field
        Key.DirectionCenter -> {
            onOk(down = event.type == KeyEventType.KeyDown)
            true
        }
        else -> false
    }

    private fun onArrow(key: Key, down: Boolean) {
        when {
            !down -> if (direction == key) direction = null
            // A key held is repeated, while the frames move the pointer
            direction == key -> Unit
            key == Key.DirectionUp && position.y <= inset && target.isAtTop && !pressed -> {
                val _ = root?.onKey(KeyPress(Key.DirectionUp))
            }
            else -> {
                direction = key
                move(key.step() * with(density) { FirstStep.toPx() })
            }
        }
    }

    private fun onOk(down: Boolean) {
        if (down == pressed) return
        pressed = down
        target.press(if (down) RemotePress.Down else RemotePress.Up, position)
    }

    private fun move(by: Offset) {
        val wanted = position + by
        val reached = wanted.within()
        movedTo = reached
        if (pressed) {
            target.drag(reached)
        } else if (reached != wanted) {
            target.scroll(reached, wanted - reached)
        }
    }

    private val inset: Float get() = with(density) { EdgeInset.toPx() }

    // Short of the edges, where the arrow would be out of sight
    private fun Offset.within() = Offset(
        x = x.coerceIn(inset, (size.width - inset).coerceAtLeast(inset)),
        y = y.coerceIn(inset, (size.height - inset).coerceAtLeast(inset)),
    )

    /** Moves it for as long as an arrow is held, slowly at first so that a small target can be hit. */
    @Composable
    fun MovingEffect() {
        val held = direction ?: return
        LaunchedEffect(this, held) {
            val start = withFrameNanos { it }
            var last = start
            while (true) {
                withFrameNanos { now ->
                    val heldFor = (now - start) / NANOS_PER_SECOND
                    val speed = SlowSpeed + (FastSpeed - SlowSpeed) * (heldFor / SECONDS_TO_FAST).coerceAtMost(1f)
                    move(held.step() * (with(density) { speed.toPx() } * ((now - last) / NANOS_PER_SECOND)))
                    last = now
                }
            }
        }
    }
}

private fun Key.step(): Offset = when (this) {
    Key.DirectionLeft -> Offset(-1f, 0f)
    Key.DirectionUp -> Offset(0f, -1f)
    Key.DirectionRight -> Offset(1f, 0f)
    else -> Offset(0f, 1f)
}

/** The arrow, whose tip is what it points at. */
@Composable
private fun PointerArrow(pointer: RemotePointer) {
    val colors = KatariTheme.colors
    val fill = if (pointer.pressed) colors.primary else colors.onMedia
    Canvas(Modifier.offset { pointer.position.round() }.size(ArrowSize)) {
        val unit = size.height / ARROW_UNITS
        val arrow = Path().apply {
            ArrowOutline.forEachIndexed { index, (x, y) ->
                if (index == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit)
            }
            close()
        }
        // The outline half under the fill keeps it apart from a page as light as itself
        drawPath(arrow, colors.media, style = Stroke(OutlineWidth.toPx(), join = StrokeJoin.Round))
        drawPath(arrow, fill)
    }
}

private val ArrowOutline = listOf(
    0f to 0f,
    0f to 17f,
    3.9f to 13.4f,
    6.6f to 19.6f,
    9.3f to 18.4f,
    6.6f to 12.4f,
    12f to 12f,
)
private const val ARROW_UNITS = 20f
private val ArrowSize = 28.dp
private val OutlineWidth = 3.dp
private val EdgeInset = 12.dp

private val FirstStep = 4.dp
private val SlowSpeed = 120.dp
private val FastSpeed = 900.dp
private const val SECONDS_TO_FAST = 1f
private const val NANOS_PER_SECOND = 1_000_000_000f
