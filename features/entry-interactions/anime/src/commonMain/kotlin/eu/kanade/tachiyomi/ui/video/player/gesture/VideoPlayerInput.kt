package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.video.engine.spi.player.VideoPlayer

/**
 * How the viewer acts on the watched picture. Android's are the touch gestures on the video's own view; desktop's are
 * the mouse and keys. The screen draws everything else over the picture.
 */
internal interface VideoPlayerInput {
    /**
     * Whether the input's pointer hovers, as desktop's mouse does: the controls stay up under it, and the timeline
     * previews under it. Where it doesn't, a mouse plugged in hovers once it is the pointer in use.
     */
    val hovers: Boolean

    /**
     * Whether a TV remote works the player, whose OK both plays the video and presses what is framed: what the video
     * stopped for or offers to skip takes the frame as it shows, and the controls hide from under it when left alone.
     */
    val byRemote: Boolean

    /** The watched [player]'s picture, framed as [target] shows it, taking the viewer's input for [target]. */
    @Composable
    fun Picture(player: VideoPlayer, target: VideoPlayerInputTarget, modifier: Modifier)

    /**
     * Whether a screen reader moves over the screen, whose user finds the controls one by one and can't tell where to
     * touch to bring hidden ones back.
     */
    @Composable
    fun usesScreenReader(): Boolean

    /** What the input does, shown on the first visit in a profile; [onDismiss] marks it seen. */
    @Composable
    fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier)
}
