package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Taps, double taps, holds and drags on the player: a tap toggles the controls, a double tap on either side seeks, a
 * hold in the speed zones boosts the speed until released, a vertical drag on the left or right half changes
 * brightness or volume, and two fingers zoom and move the picture ([VideoPlayerPinchGesture]), cancelling a drag under
 * way. Drags starting within [edgeExclusion] of the top or bottom are left alone.
 */
internal fun Modifier.videoPlayerTouch(target: VideoPlayerInputTarget, edgeExclusion: Dp): Modifier =
    pointerInput(target, edgeExclusion) {
        coroutineScope {
            val gestures = TouchGestures(
                target = target,
                scope = this,
                configuration = viewConfiguration,
                doubleTapSlop = VideoPlayerTouchMetrics.doubleTapSlop.toPx(),
                edgeExclusion = edgeExclusion.toPx(),
            )
            awaitPointerEventScope {
                while (true) gestures.onEvent(awaitPointerEvent(), size)
            }
        }
    }

private class TouchGestures(
    private val target: VideoPlayerInputTarget,
    private val scope: CoroutineScope,
    private val configuration: ViewConfiguration,
    private val doubleTapSlop: Float,
    private val edgeExclusion: Float,
) {
    private val pinch = VideoPlayerPinchGesture(target)
    private var press: TouchPress? = null
    private var tap: TouchTap? = null

    fun onEvent(event: PointerEvent, size: IntSize) {
        val changes = event.changes
        // A mouse that moves or scrolls without a button held
        if (changes.none { it.pressed || it.previousPressed }) return
        // The system took the touch over, as for a swipe home
        val cancelled = changes.any { it.isConsumed }
        changes.forEach { it.consume() }
        if (target.subtitleEditorVisible) {
            forget()
            return
        }
        val fingers = changes.filter { it.pressed }.map { it.position }
        val landed = changes.any { it.changedToDownIgnoreConsumed() }
        val current = press
        when {
            pinch.active -> pinch.onFingers(fingers)
            landed && fingers.size == 1 -> onPress(changes.first { it.pressed }.position, event.uptimeMillis, size)
            landed && fingers.size == 2 && !target.controlsLocked && !target.settingsVisible &&
                pinch.start(fingers, size) -> {
                forget()
                target.setSpeedBoostActive(false)
                target.hideControls()
            }
            current == null -> Unit
            fingers.isEmpty() -> onRelease(current, changes.first().position, event.uptimeMillis, cancelled, size)
            else -> {
                if (landed) current.cancelTap()
                onMove(current, fingers.first(), size)
            }
        }
    }

    private val PointerEvent.uptimeMillis get() = changes.first().uptimeMillis

    private fun onPress(at: Offset, timeMillis: Long, size: IntSize) {
        val waiting = tap?.takeIf { it.waits }
        waiting?.forget()
        val doubles = waiting?.liftedAtMillis?.let { lifted ->
            timeMillis - lifted in configuration.doubleTapMinTimeMillis..configuration.doubleTapTimeoutMillis &&
                (at - waiting.at).getDistance() < doubleTapSlop
        } == true
        if (!target.controlsLocked) target.setSpeedBoostActive(false)
        val seeks = doubles && seekByDoubleTap(at, size)
        val tap = if (doubles) null else TouchTap(at).also { it.awaitSecond() }
        this.tap = tap
        val press = TouchPress(at, tap, seeked = seeks)
        this.press = press
        press.hold = scope.launch {
            delay(configuration.longPressTimeoutMillis)
            tap?.forget()
            val boosts = !target.controlsLocked && target.speedBoostEligible && size.holdsSpeedAt(at)
            if (!boosts) return@launch
            press.boosts = true
            target.setSpeedBoostActive(true)
            target.registerControllerInteraction(showControls = false)
        }
    }

    private fun seekByDoubleTap(at: Offset, size: IntSize): Boolean {
        val busy = target.speedBoostActive || target.controlsLocked ||
            target.settingsVisible || target.subtitleEditorVisible
        val direction = resolveVideoPlayerSeekDirectionFromTap(at.x, size.width.toFloat()).takeUnless { busy }
            ?: return false
        target.performGestureSeek(direction)
        return true
    }

    private fun onMove(press: TouchPress, to: Offset, size: IntSize) {
        if ((to - press.at).getDistance() > configuration.touchSlop) press.cancelTap()
        if (target.controlsLocked) return
        if (press.boosts && !size.holdsSpeedAt(to)) {
            press.boosts = false
            target.setSpeedBoostActive(false)
        }
        if (target.settingsVisible || target.seekGestureModeActive) return
        val drag = press.drag ?: startDrag(press, to, size) ?: return
        press.drag = drag
        val levels = target.sideGestureLevels(drag.type)
        val share = verticalGestureFraction(press.at.y, to.y, size.width, size.height)
        target.applySideGestureLevel(drag.type, drag.from + (share * (levels.last - levels.first)).toInt())
        target.hideControls()
        target.registerControllerInteraction(showControls = false)
    }

    private fun startDrag(press: TouchPress, to: Offset, size: IntSize): SideDrag? {
        val moved = to - press.at
        val vertical = abs(moved.y) > configuration.touchSlop && abs(moved.y) > abs(moved.x) * SIDE_DRAG_VERTICAL_RATIO
        if (!vertical) return null
        val type = resolveSideGestureType(press.at.x, press.at.y, size.width, size.height, edgeExclusion) ?: return null
        return SideDrag(type, from = target.sideGestureLevel(type))
    }

    private fun onRelease(press: TouchPress, at: Offset, timeMillis: Long, cancelled: Boolean, size: IntSize) {
        this.press = null
        press.hold?.cancel()
        if (!target.controlsLocked) target.setSpeedBoostActive(false)
        if (cancelled) press.tap?.forget()
        press.tap?.lift(timeMillis)
        if (cancelled || press.drag != null || press.seeked || target.controlsLocked) return
        if (target.settingsVisible || !target.seekGestureModeActive) return
        resolveVideoPlayerSeekDirectionFromTap(at.x, size.width.toFloat())?.let(target::performGestureSeek)
    }

    private fun forget() {
        press?.cancelTap()
        press = null
        tap?.forget()
        tap = null
    }

    /**
     * A finger down and up again in one place. It toggles the controls once it can no longer become a double tap, which
     * it may until [ViewConfiguration.doubleTapTimeoutMillis] after it landed [at].
     */
    private inner class TouchTap(val at: Offset) {
        private var wait: Job? = null
        private var forgotten = false
        var liftedAtMillis: Long? = null
            private set

        val waits: Boolean get() = !forgotten && wait?.isActive == true

        fun awaitSecond() {
            wait = scope.launch {
                delay(configuration.doubleTapTimeoutMillis)
                if (liftedAtMillis != null) target.toggleControls()
            }
        }

        fun lift(timeMillis: Long) {
            if (forgotten) return
            liftedAtMillis = timeMillis
            if (wait?.isActive != true) target.toggleControls()
        }

        fun forget() {
            forgotten = true
            wait?.cancel()
        }
    }

    /** What the finger down is doing. [tap] is null once it is the second of a double tap. */
    private class TouchPress(val at: Offset, val tap: TouchTap?, val seeked: Boolean) {
        var hold: Job? = null
        var boosts = false
        var drag: SideDrag? = null

        fun cancelTap() {
            tap?.forget()
            if (!boosts) hold?.cancel()
        }
    }

    private class SideDrag(val type: VideoPlayerSideGestureType, val from: Int)
}

private fun IntSize.holdsSpeedAt(at: Offset) = isTouchInHoldSpeedZone(at.x, at.y, width, height)

private const val SIDE_DRAG_VERTICAL_RATIO = 1.35f
