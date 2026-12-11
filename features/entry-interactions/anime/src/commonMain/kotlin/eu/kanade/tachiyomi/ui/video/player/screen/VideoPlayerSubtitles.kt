package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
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
 * controls' bottom panel would cover rise above it while it shows, following it as it slides, where [bottomPanelTop]
 * says how far down the window its top is: null while it doesn't show, and for subtitles in a window of their own.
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
    bottomPanelTop: () -> Float?,
    modifier: Modifier = Modifier,
) {
    if (ui.subtitleEditorVisible) return
    val cuesFlow = remember(player) { player.state.map { it.cues }.distinctUntilChanged() }
    val cues by cuesFlow.collectAsState(initial = player.state.value.cues)
    val gapPx = with(LocalDensity.current) { KatariTheme.spacing.s.toPx() }
    val appearance = current.playback.subtitleAppearance
    // Read while drawing, like the panel's top, so neither composes the subtitles again
    val windowTop = remember { mutableFloatStateOf(0f) }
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
                controlsTop = bottomPanelTop()?.minus(windowTop.floatValue),
            )
        },
        modifier = modifier.onGloballyPositioned { windowTop.floatValue = it.positionInRoot().y },
    )
}
