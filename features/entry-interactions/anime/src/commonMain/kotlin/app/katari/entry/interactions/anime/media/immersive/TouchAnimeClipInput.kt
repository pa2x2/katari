package app.katari.entry.interactions.anime.media.immersive

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A clip worked by touch: a tap plays or pauses at once, as in Reels and Shorts, with no double tap to wait for; the
 * timeline seeks. Holding plays at 2×.
 */
internal object TouchAnimeClipInput : AnimeClipInput {
    @Composable
    override fun over(target: AnimeClipInputTarget): Modifier = Modifier.clipTouchGestures(target)
}

private fun Modifier.clipTouchGestures(target: AnimeClipInputTarget): Modifier = pointerInput(target) {
    // A tap is told as soon as the finger lifts, before the press below ends, so a hold marks itself as it starts
    var held = false
    detectTapGestures(
        onTap = { if (!held) target.togglePlayback() },
        onPress = {
            held = false
            coroutineScope {
                val boostJob = launch {
                    delay(SPEED_BOOST_PRESS_DELAY_MS)
                    held = true
                    target.setSpeedBoost(true)
                }
                try {
                    tryAwaitRelease()
                } finally {
                    boostJob.cancel()
                    if (held) target.setSpeedBoost(false)
                }
            }
        },
    )
}

private const val SPEED_BOOST_PRESS_DELAY_MS = 350L
