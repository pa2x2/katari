package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal object VideoPlayerTouchMetrics {
    /** How far apart the two taps of a double tap may land, the same as Android allows its apps. */
    val doubleTapSlop: Dp = 100.dp
}
