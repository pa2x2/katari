package eu.kanade.presentation.more.stats.recap.motion

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos

/** Fades an element down and back up for as long as the page is open, to draw the eye to it, such as a prompt to tap. */
@Composable
internal fun Modifier.recapPulse(): Modifier {
    val clock = LocalRecapClock.current
    return graphicsLayer {
        val turn = 2.0 * PI * (clock.ambientMillis % PULSE_MILLIS) / PULSE_MILLIS
        alpha = 1f - PULSE_DEPTH * ((1.0 - cos(turn)) / 2.0).toFloat()
    }
}

private const val PULSE_MILLIS = 1_800L
private const val PULSE_DEPTH = 0.45f
