package app.katari.presentation.kit.layout.scroll

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFirstOrNull
import app.katari.presentation.kit.gesture.excludeFromSystemGestures
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.sample
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

/**
 * The thumb of a fast scroller, shown for a while after each [scrolled]. It lies at the screen's edge, where a finger
 * rarely lands exactly, so a drag can also start in the room around it. That room lies over the list's own content, so
 * it takes only vertical drags: a tap there still reaches what is under it, such as a chapter's download button.
 *
 * Lay it out as a sibling of the list, over it and against its end edge: only a sibling's presses are passed on.
 */
@Composable
internal fun ScrollThumb(
    offsetY: () -> Float,
    dragged: Boolean,
    onDraggedChange: (Boolean) -> Unit,
    onDrag: (delta: Float) -> Unit,
    scrolled: Flow<Unit>,
    listScrolling: Boolean,
    thumbAllowed: () -> Boolean,
    color: Color,
    endPadding: Dp,
) {
    val currentDragged by rememberUpdatedState(dragged)
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(scrolled, alpha) {
        scrolled
            .sample(0.1.seconds)
            .collectLatest {
                if (thumbAllowed()) {
                    alpha.snapTo(1f)
                    // A thumb held still while the rows it stopped at are read stays in the hand
                    snapshotFlow { currentDragged }.first { !it }
                    delay(VisibilityDuration)
                }
                alpha.animateTo(0f, animationSpec = FadeOutAnimationSpec)
            }
    }

    val grabbable = dragged || (alpha.value > 0f && !listScrolling)
    Box(
        modifier = Modifier
            .offset { IntOffset(0, (offsetY() - GrabRoomAlong.toPx()).roundToInt()) }
            .then(if (grabbable && !dragged) Modifier.excludeFromSystemGestures() else Modifier)
            .then(if (grabbable) Modifier.thumbDrag(onDraggedChange, onDrag, endPadding) else Modifier)
            .padding(start = GrabRoomAcross, end = ThumbMargin + endPadding)
            .padding(vertical = GrabRoomAlong)
            .size(width = ThumbThickness, height = ThumbLength)
            .alpha(alpha.value)
            .background(color = color, shape = ThumbShape),
    )
}

/**
 * Drags the thumb from anywhere on this element. It watches the initial pass, since the list under it is handed the
 * shared press before this element in the main one and would scroll instead.
 */
@Composable
private fun Modifier.thumbDrag(
    onDraggedChange: (Boolean) -> Unit,
    onDrag: (delta: Float) -> Unit,
    endPadding: Dp,
): Modifier {
    val currentOnDraggedChange by rememberUpdatedState(onDraggedChange)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return this then PassPressesElement then Modifier.pointerInput(rtl, endPadding) {
        val thumbAlong = GrabRoomAlong.toPx()..(GrabRoomAlong + ThumbLength).toPx()
        val thumbAcross = (ThumbMargin + ThumbThickness + ThumbMargin + endPadding).toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val fromEdge = if (rtl) down.position.x else size.width - down.position.x
            val onThumb = down.position.y in thumbAlong && fromEdge <= thumbAcross
            // Holding the thumb isn't a long press on the row under it
            if (onThumb) down.consume()

            val start = awaitVerticalSlop(down, sidewaysToo = onThumb) ?: return@awaitEachGesture
            currentOnDraggedChange(true)
            try {
                var change: PointerInputChange? = start
                while (change != null) {
                    if (change !== start) currentOnDrag(change.positionChange().y)
                    change.consume()
                    change = awaitMove(down)
                }
            } finally {
                currentOnDraggedChange(false)
            }
        }
    }
}

/**
 * The move that takes [down] past the touch slop up or down, or null once it is lifted. Going sideways first also ends
 * it, leaving the swipe to the row under it, unless [sidewaysToo].
 */
private suspend fun AwaitPointerEventScope.awaitVerticalSlop(
    down: PointerInputChange,
    sidewaysToo: Boolean,
): PointerInputChange? {
    var moved = Offset.Zero
    while (true) {
        val change = awaitMove(down) ?: return null
        moved += change.positionChange()
        if (abs(moved.y) > viewConfiguration.touchSlop) return change
        if (!sidewaysToo && abs(moved.x) > viewConfiguration.touchSlop) return null
    }
}

private suspend fun AwaitPointerEventScope.awaitMove(down: PointerInputChange): PointerInputChange? =
    awaitPointerEvent(PointerEventPass.Initial).changes.fastFirstOrNull { it.id == down.id }?.takeIf { it.pressed }

/** Lets presses on this element also reach the siblings it lies over, until it consumes them. */
private data object PassPressesElement : ModifierNodeElement<PassPressesNode>() {
    override fun create() = PassPressesNode()

    override fun update(node: PassPressesNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "passPresses"
    }
}

private class PassPressesNode : Modifier.Node(), PointerInputModifierNode {
    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit

    override fun onCancelPointerInput() = Unit
}

internal val ThumbLength = 48.dp
private val ThumbThickness = 12.dp
private val ThumbMargin = 8.dp
private val ThumbShape = RoundedCornerShape(ThumbThickness / 2)

// With the thumb and its margin, 48 dp across from the edge
private val GrabRoomAcross = 28.dp
private val GrabRoomAlong = 12.dp

private val VisibilityDuration = 2.seconds
private val FadeOutAnimationSpec = tween<Float>(durationMillis = ScrollbarFadeDurationMillis)
