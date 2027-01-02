package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.ui.input.key.KeyEvent

/** An input that also takes keys, which the player's window hands it before anything else sees them. */
internal interface KeyedVideoPlayerInput : VideoPlayerInput {
    /** Takes [event] where it is for the player; otherwise it is the screen's, or the system's after it. */
    fun onKey(event: KeyEvent): Boolean
}
