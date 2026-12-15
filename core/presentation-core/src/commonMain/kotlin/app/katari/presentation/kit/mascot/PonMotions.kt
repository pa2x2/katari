package app.katari.presentation.kit.mascot

import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.util.lerp

/**
 * How each moving part of Pon moves, by the name the art gives its group. A drawing names only the parts that move in
 * it, so this table is the same for every pose and face. The website's `Pon.astro` moves the same parts by the same
 * keyframes in CSS: change both together.
 */
internal val PonMotions: Map<String, PonMotion> = mapOf(
    "pon-all" to PonMotion(3200, frame(0f), frame(0.5f, scaleX = 1.012f, scaleY = 1.025f), frame(1f)),
    // A sleeper's breath: slower and deeper
    "pon-sleep" to PonMotion(4800, frame(0f), frame(0.5f, scaleX = 1.016f, scaleY = 1.04f), frame(1f)),
    "pon-tail" to PonMotion(3200, frame(0f), frame(0.5f, rotation = 5f), frame(1f)),
    "pon-leaf" to PonMotion(2600, frame(0f), frame(0.5f, rotation = -7f), frame(1f)),
    // More towards the head than away: further out, the paw would leave the bust's frame
    "pon-wave" to PonMotion(1400, frame(0f, rotation = -16f), frame(0.5f, rotation = 3f), frame(1f, rotation = -16f)),
    // Shrinks as Pon breathes in and swells as it breathes out, on the sleeper's breath
    "pon-bubble" to PonMotion(
        4800,
        frame(0f, scaleX = 1.12f, scaleY = 1.12f),
        frame(0.5f, scaleX = 0.62f, scaleY = 0.62f),
        frame(1f, scaleX = 1.12f, scaleY = 1.12f),
    ),
    // The big z sets off a fifth of the breath after the small one, four fifths into its own
    "pon-z1" to riseAndFade(offsetMillis = 0),
    "pon-z2" to riseAndFade(offsetMillis = 3840),
    // Rocks on its dot and bobs
    "pon-question" to PonMotion(
        3000,
        frame(0f),
        frame(0.2f, rotation = -12f, y = -2f),
        frame(0.45f, rotation = 4f, y = -3f),
        frame(0.65f, rotation = -4f),
        frame(1f),
    ),
    "pon-glass" to PonMotion(4200, frame(0f), frame(0.3f, rotation = -4f), frame(0.65f, rotation = 3f), frame(1f)),
    // Reading: follows a line slowly, then goes back quickly to start the next
    "pon-head" to PonMotion(
        4400,
        frame(0f, rotation = -2f),
        frame(0.72f, rotation = 2.5f, easing = EaseIn),
        frame(0.82f, rotation = -2f),
        frame(1f, rotation = -2f),
    ),
    "pon-smoke" to PonMotion(
        3600,
        frame(0f, scaleX = 0.97f, scaleY = 0.97f),
        frame(0.5f, x = 1f, y = -1f, scaleX = 1.04f, scaleY = 1.04f),
        frame(1f, scaleX = 0.97f, scaleY = 0.97f),
    ),
    // Below where it's drawn: it sits near the top of the bust's frame
    "pon-leaf-off" to PonMotion(
        2200,
        frame(0f, y = 5f, rotation = -8f),
        frame(0.5f, y = 1f, rotation = 10f),
        frame(1f, y = 5f, rotation = -8f),
    ),
    // The spirals are mirrored, so they turn opposite ways
    "pon-spin-l" to PonMotion(2400, frame(0f, easing = LinearEasing), frame(1f, rotation = 360f)),
    "pon-spin-r" to PonMotion(2400, frame(0f, easing = LinearEasing), frame(1f, rotation = -360f)),
    // Looking hard: the head turns from side to side without a pause, so work that runs never looks stuck
    "pon-scan" to PonMotion(1800, frame(0f, rotation = -7f), frame(0.5f, rotation = 7f), frame(1f, rotation = -7f)),
    // The pupils look the way the head turns
    "pon-look" to PonMotion(1800, frame(0f, x = -2.2f), frame(0.5f, x = 2.2f), frame(1f, x = -2.2f)),
    "pon-blink-l" to blink(),
    "pon-blink-r" to blink(),
    // The drops well up, hang, then fall and fade
    "pon-tears" to PonMotion(
        2600,
        frame(0f, y = -2f, alpha = 0f, easing = EaseIn),
        frame(0.15f, easing = EaseIn),
        frame(0.55f, easing = EaseIn),
        frame(0.85f, y = 7f, alpha = 0f, easing = EaseIn),
        frame(1f, y = 7f, alpha = 0f),
    ),
    "pon-sweat" to PonMotion(
        3000,
        frame(0f, y = -1f, alpha = 0f, easing = EaseIn),
        frame(0.15f, easing = EaseIn),
        frame(0.5f, easing = EaseIn),
        frame(0.9f, x = 1f, y = 6f, alpha = 0f, easing = EaseIn),
        frame(1f, x = 1f, y = 6f, alpha = 0f),
    ),
)

/**
 * A part's motion: [frames] spread over [periodMillis] and repeated, starting [offsetMillis] into it. The first frame
 * is at 0 and the last at 1.
 */
internal class PonMotion(
    private val periodMillis: Int,
    private vararg val frames: PonFrame,
    private val offsetMillis: Int = 0,
) {
    /** Where the part is [millis] after Pon started moving. */
    fun at(millis: Long): PonPlacement {
        val progress = progress(millis)
        val next = next(progress) ?: return frames.last().placement
        val from = frames[next - 1]
        val to = frames[next]
        val fraction = from.easing.transform((progress - from.at) / (to.at - from.at))
        return from.placement.lerp(to.placement, fraction)
    }

    /** How long after [millis] the part stays where it is: 0 while it moves, the rest of a hold (a blink's wait). */
    fun stillFor(millis: Long): Long {
        val progress = progress(millis)
        val next = next(progress) ?: return 0
        return if (frames[next - 1].placement == frames[next].placement) {
            ((frames[next].at - progress) * periodMillis).toLong()
        } else {
            0
        }
    }

    private fun progress(millis: Long) = ((millis + offsetMillis) % periodMillis).toFloat() / periodMillis

    // The frame the part is moving towards
    private fun next(progress: Float) = frames.indexOfFirst { it.at > progress }.takeIf { it > 0 }
}

/** A keyframe: the part's [placement] at [at] of the period, eased by [easing] on the way to the next frame. */
internal class PonFrame(val at: Float, val placement: PonPlacement, val easing: Easing)

/**
 * How far a part is moved from where it's drawn: turned by [rotation] degrees and scaled about its pivot, then shifted
 * by [x], [y] in the drawing's units, and drawn at [alpha].
 */
internal data class PonPlacement(
    val rotation: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
    val alpha: Float = 1f,
) {
    fun lerp(to: PonPlacement, fraction: Float) = PonPlacement(
        rotation = lerp(rotation, to.rotation, fraction),
        scaleX = lerp(scaleX, to.scaleX, fraction),
        scaleY = lerp(scaleY, to.scaleY, fraction),
        x = lerp(x, to.x, fraction),
        y = lerp(y, to.y, fraction),
        alpha = lerp(alpha, to.alpha, fraction),
    )
}

private fun frame(
    at: Float,
    rotation: Float = 0f,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    x: Float = 0f,
    y: Float = 0f,
    alpha: Float = 1f,
    easing: Easing = EaseInOut,
) = PonFrame(at, PonPlacement(rotation, scaleX, scaleY, x, y, alpha), easing)

// Each z fades in, rises steadily and fades out, then stays away until the next breath. The small, lower z goes first,
// so the pair always comes in and leaves from the bottom up: two z's whose lives overlapped by halves read as one z
// hopping down between them.
private fun riseAndFade(offsetMillis: Int) = PonMotion(
    4800,
    frame(0f, x = -2.2f, y = 4.5f, alpha = 0f, easing = LinearEasing),
    frame(0.12f, x = -1.446f, y = 2.957f, easing = LinearEasing),
    frame(0.55f, x = 1.257f, y = -2.571f, easing = LinearEasing),
    frame(0.7f, x = 2.2f, y = -4.5f, alpha = 0f),
    frame(1f, x = 2.2f, y = -4.5f, alpha = 0f),
    offsetMillis = offsetMillis,
)

// Each open eye closes to a line on its mask and opens again
private fun blink() = PonMotion(5200, frame(0f), frame(0.93f), frame(0.955f, scaleY = 0.08f), frame(1f))
