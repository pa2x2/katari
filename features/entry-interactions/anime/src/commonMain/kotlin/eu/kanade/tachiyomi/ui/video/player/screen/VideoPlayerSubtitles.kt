package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.subtitle.VideoSubtitles
import eu.kanade.tachiyomi.ui.video.player.subtitle.videoSubtitleLayout
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.PictureFraming

/**
 * The player's text and picture subtitles over the video, in the viewer's appearance, for a picture of [aspectRatio]
 * shown with [framing]. They move into the band under a fitted picture unless [keepSubtitlesInPicture]. Those the
 * [bottomControls] would cover rise above them while they show, following them as they slide: their bounds in the
 * window, empty while none shows and for subtitles in a window of their own. Subtitles the player draws itself rise too.
 * While the subtitle editor is open, its own preview shows instead.
 */
@Composable
internal fun VideoPlayerSubtitles(
    player: VideoPlayer,
    current: VideoPlayerViewModel.State.Ready,
    ui: VideoPlayerWatchUiState,
    aspectRatio: Float?,
    framing: PictureFraming,
    keepSubtitlesInPicture: Boolean,
    bottomControls: () -> List<Rect>,
    modifier: Modifier = Modifier,
) {
    // Read while drawing, like the controls, so neither composes the subtitles again
    val area = remember { mutableStateOf(Rect.Zero) }
    val placed = modifier.onGloballyPositioned { area.value = Rect(it.positionInWindow(), it.size.toSize()) }
    DrawnSubtitleRise(player, aspectRatio, framing, area::value, bottomControls)
    if (ui.subtitleEditorVisible) return
    val cuesFlow = remember(player) { player.state.map { it.cues }.distinctUntilChanged() }
    val cues by cuesFlow.collectAsState(initial = player.state.value.cues)
    val gapPx = with(LocalDensity.current) { KatariTheme.spacing.s.toPx() }
    val appearance = current.playback.subtitleAppearance
    VideoSubtitles(
        cues = cues,
        appearance = appearance,
        layout = { width, height ->
            videoSubtitleLayout(
                playerWidth = width,
                playerHeight = height,
                aspectRatio = aspectRatio,
                framing = framing,
                appearance = appearance,
                keepInPicture = keepSubtitlesInPicture,
                gapPx = gapPx,
                controls = bottomControls().map { it.translate(-area.value.topLeft) },
            )
        },
        modifier = placed,
    )
}
