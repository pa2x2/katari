package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerGestureGuide
import eu.kanade.tachiyomi.ui.video.player.surface.VideoSurfaces
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Touch gestures ([videoPlayerTouch]), and a plugged-in mouse's moves over the picture ([videoPlayerMouseHover]). */
internal class TouchVideoPlayerInput(private val surfaces: VideoSurfaces) : VideoPlayerInput {
    override val hovers = false
    override val byRemote = false

    @Composable
    override fun Picture(player: VideoPlayer, target: VideoPlayerInputTarget, modifier: Modifier) {
        Box(modifier = modifier) {
            surfaces.Picture(
                player = player,
                framing = { target.pictureFraming },
                aspectRatio = { target.videoAspectRatio },
                modifier = Modifier
                    .matchParentSize()
                    .videoPlayerMouseHover(target)
                    .videoPlayerTouch(target, edgeExclusion = KatariTheme.sizes.touchTarget),
            )
            DescribedPicture(target, modifier = Modifier.matchParentSize())
        }
    }

    /** What a screen reader says of the picture and does on it; touches pass through to the picture. */
    @Composable
    private fun DescribedPicture(target: VideoPlayerInputTarget, modifier: Modifier) {
        val playing by remember(target) { derivedStateOf { target.meansToPlay } }
        val state = stringResource(if (playing) MR.strings.anime_playback_playing else MR.strings.paused)
        val action = stringResource(
            if (target.controlsVisible) {
                MR.strings.anime_playback_hide_controls
            } else {
                MR.strings.anime_playback_show_controls
            },
        )
        Box(
            modifier = modifier.semantics {
                contentDescription = target.title
                stateDescription = state
                onClick(label = action) {
                    target.toggleControls()
                    true
                }
            },
        )
    }

    @Composable
    override fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier) {
        VideoPlayerGestureGuide(seekStepSeconds = seekStepSeconds, onDismiss = onDismiss, modifier = modifier)
    }
}
