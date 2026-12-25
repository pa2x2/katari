package app.katari.presentation.kit.pager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Turns the pages of a [BookPager] as leaves. The page shown stays [pager]'s, which a turn moves on to the page it
 * heads for once it is sure to get there, and which reports a scroll in progress while a leaf is held or turning.
 */
@Stable
class PageTurnState internal constructor(val pager: PagerState) {
    private val drags = MutableInteractionSource()

    /**
     * A person's drags of a leaf, as [DragInteraction]s, and their clicks on a lifted corner, which start and stop one at
     * once; [pager]'s own source has none while pages turn as leaves.
     */
    val interactionSource: InteractionSource get() = drags

    /** Where the pager's pages turn, which [BookPager] keeps current; null before it is laid out. */
    internal var layout: LeafLayout? = null

    /** Each composed page's recording, by its key. */
    internal val pages = mutableMapOf<Any, PageRecording>()

    private var turning by mutableStateOf<LeafPose?>(null)
    private var owner: Any? = null
    private var drag: LeafDrag? = null
    private var hover by mutableStateOf<LiftedCorner?>(null)
    private val peel = Animatable(0f)
    private var letDown: Job? = null

    /** The corner a mouse pointer lifts, unless the pages have moved on from the one it was lifted on. */
    private val liftedCorner: LiftedCorner? get() = hover?.takeIf { it.plan.from == pager.currentPage }

    /** The leaf to draw over the pages: one turning or held, or a corner a mouse pointer lifts. */
    internal val shown: LeafPose?
        get() = turning ?: liftedCorner?.pose(peel.value)

    /** Whether a leaf is up, which [BookPager] draws in the pages' place. */
    internal val covers by derivedStateOf { turning != null || (liftedCorner != null && peel.value > 0f) }

    /**
     * Turns to [page]: a neighbour's leaf turns over from its bottom corner, or from a corner the mouse pointer has
     * lifted on its way, and any other page shows at once. A turn under way ends where it was going first, so turns
     * asked for quickly each go a page further. Nothing turns while a person holds a leaf.
     */
    suspend fun turnTo(page: Int) {
        if (drag != null) return
        val from = pager.currentPage
        if (page == from) return
        val layout = layout
        val toward = if (layout?.reverseLayout == true) from - page else page - from
        val plan = layout?.takeIf { abs(page - from) == 1 }?.plan(from, toward, pager.pageCount)
        if (plan == null) {
            pager.scrollToPage(page)
            return
        }
        val lifted = liftedCorner?.takeIf { it.plan.to == plan.to }?.pose(peel.value)
        dropHover()
        val me = Any()
        pager.scroll {
            // The page a turn heads for is the one shown, so a turn asked for meanwhile goes on from it
            show(page)
            owner = me
            try {
                if (lifted != null) {
                    settle(lifted, plan.completesTurnedOver, LIFTED_TURN_MILLIS)
                } else {
                    val space = plan.turn.space
                    val grab = Offset(space.width, space.height)
                    animate(0f, 1f, animationSpec = tween(TURN_MILLIS, easing = EaseInOutSine)) { progress, _ ->
                        val along = if (plan.completesTurnedOver) progress else 1f - progress
                        val held = Offset(
                            space.width * (1f - 2f * along),
                            space.height * (1f - TURN_LIFT * sin(PI.toFloat() * along)),
                        )
                        turning = LeafPose(plan.turn, grab, space.clampHeld(grab, held))
                    }
                }
            } finally {
                if (owner === me) {
                    turning = null
                    owner = null
                }
            }
        }
    }

    /**
     * Starts a drag that pressed at [start] and has reached [now], or returns null where no leaf turns that way. With
     * two pages the page held decides the way; with one, the way the drag moves does. A lifted corner is held where
     * it is lifted to.
     */
    internal fun startDrag(start: Offset, now: Offset, scope: CoroutineScope): LeafDrag? {
        val layout = layout ?: return null
        val lifted = liftedCorner?.takeIf { it.near(start) }
        val plan = lifted?.plan ?: run {
            val toward = when {
                layout.spread -> if (start.x >= layout.spine) 1 else -1
                (now.x - start.x) * layout.leafSide < 0f -> layout.leafSide
                else -> -layout.leafSide
            }
            layout.plan(pager.currentPage, toward, pager.pageCount)
        } ?: return null
        val space = plan.turn.space
        val pose = lifted?.pose(peel.value) ?: run {
            val grab = Offset(space.width, space.toLeaf(start).y.coerceIn(0f, space.height))
            val held = if (plan.completesTurnedOver) grab else Offset(-grab.x, grab.y)
            LeafPose(plan.turn, grab, held)
        }
        dropHover()
        val drag = LeafDrag(plan, pose, pose.held - space.toLeaf(start), start)
        this.drag = drag
        drags.tryEmit(drag.interaction)
        scope.launch {
            val me = Any()
            try {
                pager.scroll(MutatePriority.UserInput) {
                    owner = me
                    turning = drag.pose
                    drag.active = true
                    val release = drag.release.await()
                    drag.active = false
                    // Let go, the leaf goes on by itself, and a turn asked for meanwhile ends it where it was going
                    if (this@PageTurnState.drag === drag) this@PageTurnState.drag = null
                    val turnedOver = release.turnsOver(drag, layout)
                    // Pages the reader added before the one held meanwhile moved it, and the turn goes on from there
                    val to = pager.currentPage + plan.to - plan.from
                    if (turnedOver == plan.completesTurnedOver && to in 0 until pager.pageCount) show(to)
                    settle(drag.pose, turnedOver, RELEASE_MILLIS)
                }
            } finally {
                drag.active = false
                if (this@PageTurnState.drag === drag) this@PageTurnState.drag = null
                if (owner === me) {
                    turning = null
                    owner = null
                }
            }
        }
        return drag
    }

    internal fun dragTo(drag: LeafDrag, position: Offset) {
        val pose = drag.pose
        val space = pose.space
        drag.travel = maxOf(drag.travel, abs(position.x - drag.start.x))
        // Grabbed away from the edge, the edge catches up with the pointer as it goes the first third of the page across,
        // and not as it goes up or down, which would carry a leaf held far from the pointer over the middle and turn it
        val lag = (1f - drag.travel / (CATCH_UP * space.width)).coerceAtLeast(0f).pow(2)
        val held = space.toLeaf(position) + drag.offset * lag
        drag.pose = LeafPose(pose.turn, pose.grab, space.clampHeld(pose.grab, held))
        if (drag.active) turning = drag.pose
    }

    /** Lets go of [drag] at [velocity] pixels a second, or [cancelled], which lets the leaf fall back. */
    internal fun release(drag: LeafDrag, velocity: Velocity, cancelled: Boolean) {
        drag.release.complete(Release(velocity, cancelled))
        drags.tryEmit(
            if (cancelled) DragInteraction.Cancel(drag.interaction) else DragInteraction.Stop(drag.interaction),
        )
    }

    /** Lifts the corner a mouse pointer rests near at [position], or lets a lifted one down when it is null or moves away. */
    internal fun hoverAt(position: Offset?, scope: CoroutineScope) {
        val layout = layout
        val corner = if (position == null || layout == null || turning != null || pager.isScrollInProgress) {
            null
        } else {
            layout.cornerNear(position, pager.currentPage, pager.pageCount)
        }
        val current = hover
        if (corner == null) {
            if (current == null || letDown?.isActive == true) return
            letDown = scope.launch {
                peel.animateTo(0f, tween(PEEL_MILLIS))
                if (hover === current) hover = null
            }
            return
        }
        val down = letDown?.takeIf { it.isActive }
        letDown = null
        down?.cancel()
        if (current != null && corner.sameAs(current)) {
            // Back on the corner before it lies flat, which lifts it again
            if (down != null) scope.launch { peel.animateTo(1f, tween(PEEL_MILLIS)) }
            return
        }
        hover = corner
        scope.launch {
            peel.snapTo(0f)
            peel.animateTo(1f, tween(PEEL_MILLIS))
        }
    }

    /** The page a lifted corner near [position] turns to, or null where none is lifted there. */
    internal fun liftedCornerAt(position: Offset): Int? = liftedCorner?.takeIf { it.near(position) }?.plan?.to

    /** Turns to [page] the leaf whose lifted corner a person clicked. */
    internal fun clickCorner(page: Int, scope: CoroutineScope) {
        val click = DragInteraction.Start()
        drags.tryEmit(click)
        drags.tryEmit(DragInteraction.Stop(click))
        scope.launch { turnTo(page) }
    }

    private fun dropHover() {
        letDown?.cancel()
        letDown = null
        hover = null
    }

    private fun ScrollScope.show(page: Int) = with(pager) {
        updateTargetPage(page)
        updateCurrentPage(page)
    }

    /** Lets [pose]'s leaf go on by itself until it lies turned over or back where it was. */
    private suspend fun settle(pose: LeafPose, turnedOver: Boolean, longest: Int) {
        val from = pose.held
        val to = if (turnedOver) Offset(-pose.grab.x, pose.grab.y) else pose.grab
        val distance = (to - from).getDistance()
        val millis = (SETTLE_BASE_MILLIS + distance / (2f * pose.space.width) * SETTLE_PER_TWO_WIDTHS_MILLIS)
            .toInt().coerceIn(SETTLE_SHORTEST_MILLIS, longest)
        animate(0f, 1f, animationSpec = tween(millis, easing = EaseOutCubic)) { progress, _ ->
            val held = from + (to - from) * progress
            turning = LeafPose(pose.turn, pose.grab, pose.space.clampHeld(pose.grab, held))
        }
    }

    /** Whether a leaf let go at [this] turns over: when thrown, the way it was thrown, or else when past the middle. */
    private fun Release.turnsOver(drag: LeafDrag, layout: LeafLayout): Boolean {
        val pose = drag.pose
        if (cancelled) return !drag.plan.completesTurnedOver
        val alongLeaf = pose.turn.side * velocity.x
        val threshold = layout.throwVelocity
        return when {
            alongLeaf < -threshold -> true
            alongLeaf > threshold -> false
            layout.spread -> pose.held.x < 0f
            else -> pose.held.x < pose.space.width / 2f
        }
    }
}

/** The state of a [BookPager] over [pager], which turns its pages as leaves from code. */
@Composable
fun rememberPageTurnState(pager: PagerState): PageTurnState = remember(pager) { PageTurnState(pager) }

/**
 * Where a [BookPager]'s leaves turn, in pixels: a box [width] by [height] whose spine is [spine] from its left, on
 * [paper] that reaches past it where the reader draws margins round it. One page alone lies on [leafSide] of its
 * spine, 1 for the right. Pages follow each other to the right unless [reverseLayout],
 * [key] names each page by its index, and [leaves] gives the parts a page marks with [pageLeaf].
 * A leaf let go faster than [throwVelocity] pixels a second goes the way it was thrown; a mouse pointer within
 * [cornerReach] of an outer corner lifts it by [lift] toward the spine and the middle.
 */
internal class LeafLayout(
    val width: Float,
    val height: Float,
    val paper: Rect,
    val spine: Float,
    val spread: Boolean,
    val leafSide: Int,
    val reverseLayout: Boolean,
    val key: (Int) -> Any,
    val leaves: (key: Any) -> List<MarkedLeaf>,
    val throwVelocity: Float,
    val cornerReach: Float,
    val lift: Offset,
) {
    /**
     * Where the leaf on [side] of the spine lies: the part of that side [marked] covers when its middle lies there and
     * it doesn't run on across the side, or else all of the paper on it, margins included. One page alone turns about
     * the inner edge of the part it marks.
     */
    private fun space(side: Int, marked: MarkedLeaf?): LeafSpace {
        val half = half(side)
        val leaf = marked?.takeUnless { it.runsOnAcross(half) }?.bounds?.takeIf { half.contains(it.center) }
            ?.intersect(half) ?: half
        val leafSpine = when {
            spread -> spine
            side > 0 -> leaf.left
            else -> leaf.right
        }
        val leafWidth = if (side > 0) leaf.right - leafSpine else leafSpine - leaf.left
        val maxRadius = MAX_RADIUS_SHARE * minOf(leafWidth, leaf.height)
        return LeafSpace(leafWidth, leaf.height, maxRadius, side, leafSpine, leaf.top)
    }

    /**
     * The part the page [key] marks that lies most on [side] of the spine, if one lies there at all: a page shown alone
     * across two halves marks one part over both, and a half's own part outranks a zoomed neighbour's reaching into it.
     */
    private fun marked(side: Int, key: Any): MarkedLeaf? = half(side).let { half ->
        leaves(key)
            .map { leaf -> leaf to leaf.bounds.intersect(half) }
            .filter { (_, part) -> part.width > 0f && part.height > 0f }
            .maxByOrNull { (leaf, part) -> part.width * part.height / (leaf.bounds.width * leaf.bounds.height) }
            ?.first
    }

    private fun half(side: Int): Rect = if (side > 0) {
        Rect(spine, paper.top, paper.right, paper.bottom)
    } else {
        Rect(paper.left, paper.top, spine, paper.bottom)
    }

    /** Where a pointer, which is only seen over the pager, comes nearest to [point] on the paper. */
    fun nearestOnPager(point: Offset): Offset = Offset(point.x.coerceIn(0f, width), point.y.coerceIn(0f, height))

    /**
     * The turn from page [from] to its neighbour [toward] it on screen, 1 for the right, or null where there is none.
     * Two pages turn the half on that side over the spine. One page alone lifts off to uncover the next when its
     * neighbour lies past its free edge, and otherwise the neighbour's leaf comes back over it, a turn played backwards.
     */
    fun plan(from: Int, toward: Int, pageCount: Int): LeafPlan? {
        val to = from + if (reverseLayout) -toward else toward
        if (to !in 0 until pageCount) return null
        val fromKey = key(from)
        val toKey = key(to)
        return when {
            spread -> {
                val leaf = marked(toward, fromKey)
                LeafPlan(
                    LeafTurn(
                        space(toward, leaf),
                        leaf = fromKey,
                        under = toKey,
                        back = toKey,
                        still = fromKey,
                        paper = leaf?.paper,
                        // The half of the page turned to that lands on the leaf's back lies on the other side now
                        backPaper = marked(-toward, toKey)?.paper,
                    ),
                    from,
                    to,
                    true,
                )
            }
            toward == leafSide -> {
                val leaf = marked(toward, fromKey)
                LeafPlan(
                    LeafTurn(
                        space(toward, leaf),
                        leaf = fromKey,
                        under = toKey,
                        back = null,
                        still = fromKey,
                        paper = leaf?.paper,
                        backPaper = leaf?.paper,
                    ),
                    from,
                    to,
                    true,
                )
            }
            else -> {
                val leaf = marked(leafSide, toKey)
                LeafPlan(
                    LeafTurn(
                        space(leafSide, leaf),
                        leaf = toKey,
                        under = fromKey,
                        back = null,
                        still = fromKey,
                        paper = leaf?.paper,
                        backPaper = leaf?.paper,
                    ),
                    from,
                    to,
                    false,
                )
            }
        }
    }

    /** The outer corner of the leaf near [position] that turns on from page [current], if any. */
    fun cornerNear(position: Offset, current: Int, pageCount: Int): LiftedCorner? {
        val sides = if (spread) listOf(1, -1) else listOf(leafSide)
        for (side in sides) {
            val plan = plan(current, side, pageCount)?.takeIf { it.completesTurnedOver } ?: continue
            val space = plan.turn.space
            for (top in listOf(true, false)) {
                val corner = nearestOnPager(space.toPager(Offset(space.width, if (top) 0f else space.height)))
                if ((position - corner).getDistance() < cornerReach) return LiftedCorner(this, plan, top)
            }
        }
        return null
    }
}

/**
 * A turn from page [from] to page [to] by [turn]'s leaf, which gets there once it lies turned over when
 * [completesTurnedOver].
 */
internal class LeafPlan(val turn: LeafTurn, val from: Int, val to: Int, val completesTurnedOver: Boolean)

/** A leaf's outer corner, [top] or bottom, lifted toward the spine by a mouse pointer resting near it. */
internal class LiftedCorner(private val layout: LeafLayout, val plan: LeafPlan, private val top: Boolean) {
    private val space = plan.turn.space
    private val grab = Offset(space.width, if (top) 0f else space.height)

    fun pose(peel: Float): LeafPose {
        val held = grab + Offset(-layout.lift.x, if (top) layout.lift.y else -layout.lift.y) * peel
        return LeafPose(plan.turn, grab, space.clampHeld(grab, held))
    }

    fun near(position: Offset): Boolean =
        (position - layout.nearestOnPager(space.toPager(grab))).getDistance() < layout.cornerReach

    fun sameAs(other: LiftedCorner): Boolean =
        other.plan.from == plan.from && other.plan.to == plan.to && other.top == top
}

/** A held leaf: where it is now, how far the pointer is from it, and where the press began. */
internal class LeafDrag(val plan: LeafPlan, var pose: LeafPose, val offset: Offset, val start: Offset) {
    val interaction = DragInteraction.Start()
    val release = CompletableDeferred<Release>()
    var travel = 0f

    /** Whether the turn holds the pager, so the leaf drawn follows this drag. */
    var active = false
}

internal class Release(val velocity: Velocity, val cancelled: Boolean)

private val EaseOutCubic = Easing { 1f - (1f - it).pow(3) }
private val EaseInOutSine = Easing { -(cos(PI.toFloat() * it) - 1f) / 2f }

private const val TURN_MILLIS = 620
private const val LIFTED_TURN_MILLIS = 520
private const val RELEASE_MILLIS = 460
private const val SETTLE_SHORTEST_MILLIS = 140
private const val SETTLE_BASE_MILLIS = 120f
private const val SETTLE_PER_TWO_WIDTHS_MILLIS = 420f
private const val PEEL_MILLIS = 160

// The cylinder a leaf rolls round is at most this share of the leaf's shorter side across
private const val MAX_RADIUS_SHARE = 0.16f

// A turn by itself lifts the bottom corner this share of the height on its way over
private const val TURN_LIFT = 0.16f

// A leaf grabbed away from its edge brings the edge under the pointer over this share of its width
private const val CATCH_UP = 0.35f
