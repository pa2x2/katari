package app.katari.presentation.kit.pager

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * How a leaf bends as it turns, in leaf space: the spine runs down x = 0 from (0, 0) to (0, height), and the leaf lies
 * flat on [0, width] beside it. The leaf rolls around a cylinder of `radius` whose axis is the line where
 * dot(point, direction) = axis: the leaf's material up to the axis lies flat where it is, the next half turn of it wraps
 * over the cylinder, and the rest lies face down, reflected back across the line half a turn past the axis. A leaf is
 * held at its grabbed point, which lies at `grab` when flat and is pulled to `held`.
 */

/**
 * The leaf's size in leaf space and the radius it bends to at most, in pixels, and where it lies in the pager: on [side]
 * of its spine, 1 for the right, which runs down from ([spine], [top]).
 */
internal class LeafSpace(
    val width: Float,
    val height: Float,
    val maxRadius: Float,
    val side: Int,
    val spine: Float,
    val top: Float,
) {
    /** The leaf lying flat, corner by corner. */
    val rect: List<Offset> = listOf(Offset.Zero, Offset(width, 0f), Offset(width, height), Offset(0f, height))

    /** Where the leaf lies flat in the pager. */
    val area: Rect = Rect(minOf(spine, spine + side * width), top, maxOf(spine, spine + side * width), top + height)

    fun toLeaf(pager: Offset): Offset = Offset(side * (pager.x - spine), pager.y - top)

    fun toPager(leaf: Offset): Offset = Offset(spine + side * leaf.x, top + leaf.y)
}

internal class Curl(val direction: Offset, val axis: Float, val radius: Float) {
    /**
     * Where the leaf's material [past] the axis along [direction] shows along it: where it lies, around the cylinder,
     * or face down past it.
     */
    fun shownAt(past: Float): Float = when {
        past <= 0f -> past
        past <= HALF_TURN * radius -> radius * sin(past / radius)
        else -> HALF_TURN * radius - past
    }
}

/**
 * Keeps [held] where a leaf bound at its spine can bring its point [grab]: no farther from either end of the spine
 * than [grab] lies from it, and never past where the leaf lies flat.
 */
internal fun LeafSpace.clampHeld(grab: Offset, held: Offset): Offset {
    val toTop = hypot(grab.x, grab.y)
    val toBottom = hypot(grab.x, grab.y - height)
    var x = min(held.x, grab.x)
    var y = held.y
    repeat(CLAMP_PASSES) {
        val top = hypot(x, y)
        if (top > toTop) {
            x *= toTop / top
            y *= toTop / top
        }
        val bottom = hypot(x, y - height)
        if (bottom > toBottom) {
            x *= toBottom / bottom
            y = height + (y - height) * toBottom / bottom
        }
    }
    return Offset(x, y)
}

/**
 * Places the cylinder so the leaf's point [grab] shows at [held], or null while the leaf lies flat. The radius shrinks
 * so the cylinder never crosses the spine, which also lets the leaf land flat at the end of a turn.
 */
internal fun LeafSpace.curlOf(grab: Offset, held: Offset): Curl? {
    val dx = grab.x - held.x
    val dy = grab.y - held.y
    val distance = hypot(dx, dy)
    if (distance < MIN_LIFT) return null
    val direction = Offset(dx / distance, dy / distance)
    val grabAlong = grab.x * direction.x + grab.y * direction.y
    val heldAlong = held.x * direction.x + held.y * direction.y
    val bisector = (grabAlong + heldAlong) / 2f
    val spineBound = 2f * (bisector - max(0f, height * direction.y)) / HALF_TURN
    val radius = spineBound.coerceIn(0f, maxRadius).takeIf { it >= MIN_RADIUS } ?: 0f
    val axis = if (radius == 0f || distance >= HALF_TURN * radius) {
        bisector - HALF_TURN * radius / 2f
    } else {
        // The grabbed point is still on the cylinder: find how far round it is
        var low = 0f
        var high = HALF_TURN
        repeat(BISECTION_STEPS) {
            val middle = (low + high) / 2f
            if (radius * (middle - sin(middle)) < distance) low = middle else high = middle
        }
        grabAlong - radius * (low + high) / 2f
    }
    return Curl(direction, axis, radius)
}

/** An affine map of the plane: x' = [a] x + [b] y + [tx], y' = [c] x + [d] y + [ty]. */
internal class Affine(
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val tx: Float,
    val ty: Float,
) {
    fun map(point: Offset): Offset = Offset(a * point.x + b * point.y + tx, c * point.x + d * point.y + ty)

    /** This map after [first]. */
    fun after(first: Affine): Affine = Affine(
        a = a * first.a + b * first.c,
        b = a * first.b + b * first.d,
        c = c * first.a + d * first.c,
        d = c * first.b + d * first.d,
        tx = a * first.tx + b * first.ty + tx,
        ty = c * first.tx + d * first.ty + ty,
    )

    /** The map that undoes this one; null for one that flattens the plane, which nothing undoes. */
    fun inverse(): Affine? {
        val det = a * d - b * c
        if (det == 0f) return null
        val ia = d / det
        val ib = -b / det
        val ic = -c / det
        val id = a / det
        return Affine(ia, ib, ic, id, -(ia * tx + ib * ty), -(ic * tx + id * ty))
    }

    companion object {
        /**
         * Moves the leaf's material whose distance past [curl]'s axis is from [from] to [to] to where it shows, along a
         * straight line between the two ends: exact for the flat parts, and a chord of the cylinder in between.
         */
        fun band(curl: Curl, from: Float, to: Float): Affine {
            val shownFrom = curl.shownAt(from)
            val stretch = (curl.shownAt(to) - shownFrom) / (to - from)
            val dir = curl.direction
            val shift = shownFrom - stretch * from - (stretch - 1f) * curl.axis
            return Affine(
                a = 1f + (stretch - 1f) * dir.x * dir.x,
                b = (stretch - 1f) * dir.x * dir.y,
                c = (stretch - 1f) * dir.x * dir.y,
                d = 1f + (stretch - 1f) * dir.y * dir.y,
                tx = shift * dir.x,
                ty = shift * dir.y,
            )
        }
    }
}

/** The part of the convex polygon [points] where dot(point, [normal]) is at most [limit]. */
internal fun List<Offset>.clippedTo(normal: Offset, limit: Float): List<Offset> {
    if (isEmpty()) return this
    val clipped = ArrayList<Offset>(size + 1)
    fun inside(point: Offset) = point.x * normal.x + point.y * normal.y <= limit
    for (index in indices) {
        val current = this[index]
        val next = this[(index + 1) % size]
        val currentIn = inside(current)
        if (currentIn) clipped += current
        if (currentIn != inside(next)) {
            val currentAlong = current.x * normal.x + current.y * normal.y
            val nextAlong = next.x * normal.x + next.y * normal.y
            val t = (limit - currentAlong) / (nextAlong - currentAlong)
            clipped += current + (next - current) * t
        }
    }
    return clipped
}

/** The part of [points] whose distance past [curl]'s axis is between [from] and [to]. */
internal fun List<Offset>.bandOf(curl: Curl, from: Float, to: Float): List<Offset> =
    clippedTo(curl.direction, curl.axis + to).clippedTo(-curl.direction, -(curl.axis + from))

internal const val HALF_TURN = PI.toFloat()

// A pull shorter than this, in pixels, leaves the leaf flat
private const val MIN_LIFT = 0.3f

// A cylinder narrower than this, in pixels, is a fold
private const val MIN_RADIUS = 0.5f

private const val CLAMP_PASSES = 4
private const val BISECTION_STEPS = 40
