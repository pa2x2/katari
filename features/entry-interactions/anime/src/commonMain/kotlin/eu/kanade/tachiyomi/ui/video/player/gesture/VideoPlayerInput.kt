package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.video.engine.spi.player.VideoPlayer

/**
 * How the viewer acts on the watched picture, which a platform picks by what it is used with: touch
 * ([TouchVideoPlayerInput]), a mouse and keys ([PointerVideoPlayerInput]) or a remote ([RemoteVideoPlayerInput]). The
 * screen draws everything else over the picture.
 */
internal interface VideoPlayerInput {
    /**
     * Whether the input's pointer hovers, as a mouse that is always there does: the controls stay up under it, and the timeline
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

    /** What the input does, shown on the first visit in a profile; [onDismiss] marks it seen. */
    @Composable
    fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier)
}
