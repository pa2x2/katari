package app.katari.presentation.kit.pager

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * What moves the screens of a [ScreenPager]: a finger on a screen, or one a pager inside a screen hands on from its
 * last page. Scrolling left over inside a screen doesn't, so the screens take no part in nested scrolling: Compose
 * reports a tab row bringing its tab into view as a finger too, and with something to take what the row has no room
 * for, that scroll never ended and carried the screens along.
 *
 * [forwardSign] is 1 where a finger moving left goes to the next screen, -1 in a right-to-left layout.
 */
internal class ScreenSwipe(
    val pager: PagerState,
    private val fling: TargetedFlingBehavior,
    private val scope: CoroutineScope,
    private val forwardSign: Float,
    private val enabled: () -> Boolean,
) {
    /** For the screens' own scrolling modifier. */
    val scrollable = object : ScrollableState by pager {
        override fun dispatchRawDelta(delta: Float) = 0f
    }

    /** Shared by every pager in the screens, so a touchpad swipe that turned to a screen doesn't turn its pages too. */
    val turns = WheelTurns()

    /** Goes [step] screens on by a wheel or touchpad; false where there is none to go to. */
    fun turn(step: Int): Boolean {
        val target = pager.turnTarget(step)
        if (!enabled() || target !in 0 until pager.pageCount) return false
        scope.launch { pager.animateScrollToPage(target) }
        return true
    }

    /** How far a swipe starting now may take the screens, in screens: one either way, where there is one. */
    fun reach(): ClosedFloatingPointRange<Float> {
        if (!enabled() || pager.isScrollInProgress) return 0f..0f
        return (if (pager.currentPage > 0) -1f else 0f)..(if (pager.currentPage < pager.pageCount - 1) 1f else 0f)
    }

    /** The screens following a finger that a pager inside one still holds, until [release]. */
    inner class Handover {
        private val moves = Channel<Float>(Channel.UNLIMITED)
        private var velocity = 0f
        private val screenWidth = pager.layoutInfo.pageSize.toFloat()

        /** How far the screens are from where the swipe found them, in pixels, positive towards the next one. */
        private var offset = 0f

        // One scroll from the first move to the end of the fling, so nothing takes the screens to be at rest between
        private val following = scope.launch {
            pager.scroll(MutatePriority.UserInput) {
                for (move in moves) scrollBy(move)
                with(fling) { val _ = performFling(-velocity * forwardSign) }
            }
        }

        val isAway get() = offset != 0f
        val isForward get() = offset > 0f

        /** Takes of a finger's [delta] what moves the screens within [range], where 1 is the next screen. */
        fun take(delta: Float, range: ClosedFloatingPointRange<Float>): Float {
            val next = (offset - delta * forwardSign)
                .coerceIn(range.start * screenWidth, range.endInclusive * screenWidth)
            val move = next - offset
            offset = next
            if (move != 0f) moves.trySend(move)
            return -move * forwardSign
        }

        /** Lets the screens come to rest as a finger leaving at [velocity] would. */
        fun release(velocity: Float): Job {
            this.velocity = velocity
            moves.close()
            return following
        }
    }
}

/** The swipe of the [ScreenPager] this is in, if any. */
internal val LocalScreenSwipe = staticCompositionLocalOf<ScreenSwipe?> { null }

/** The page [step] pages on. A turn under way already counts, so a quick next one goes on from where it is going. */
internal fun PagerState.turnTarget(step: Int): Int = (if (isScrollInProgress) targetPage else currentPage) + step

/** Has a swipe that starts with [pages] at rest on their first or last page go on to the screen beside. */
@Composable
internal fun Modifier.handsSwipesOn(pages: PagerState, swipe: ScreenSwipe): Modifier {
    val handing = remember(pages, swipe) { HandsSwipesOn(pages, swipe) }
    LaunchedEffect(handing) {
        pages.interactionSource.interactions.collect {
            when (it) {
                is DragInteraction.Start -> handing.onDragStart()
                is DragInteraction.Cancel -> handing.onDragLost()
            }
        }
    }
    DisposableEffect(handing) {
        // The finger's events end with the pager it was on
        onDispose { handing.onDragLost() }
    }
    return nestedScroll(handing)
}

private class HandsSwipesOn(
    private val pages: PagerState,
    private val swipe: ScreenSwipe,
) : NestedScrollConnection {
    private var range = 0f..0f
    private var handover: ScreenSwipe.Handover? = null

    fun onDragStart() {
        val reach = swipe.reach()
        val atRest = abs(pages.currentPageOffsetFraction) < AT_REST_FRACTION
        val back = if (atRest && pages.currentPage == 0) reach.start else 0f
        val on = if (atRest && pages.currentPage == pages.pageCount - 1) reach.endInclusive else 0f
        range = back..on
    }

    fun onDragLost() {
        val _ = release(0f)
    }

    private fun release(velocity: Float): Job? {
        range = 0f..0f
        return handover?.release(velocity).also { handover = null }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val handover = handover?.takeIf { it.isAway && source == NestedScrollSource.UserInput } ?: return Offset.Zero
        // What is left once the screen is back in place goes to the pages
        val side = if (handover.isForward) 0f..range.endInclusive else range.start..0f
        val taken = handover.take(available.x, side)
        return Offset(if (handover.isAway) available.x else taken, 0f)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.x == 0f) return Offset.Zero
        if (range.start == range.endInclusive) return Offset.Zero
        val handover = handover ?: swipe.Handover().also { handover = it }
        return Offset(handover.take(available.x, range), 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val away = handover?.isAway == true
        release(available.x)?.join()
        return if (away) Velocity(available.x, 0f) else Velocity.Zero
    }
}

/** How far from its page a pager still counts as at rest: its snapping ends within a pixel. */
internal const val AT_REST_FRACTION = 1e-3f
