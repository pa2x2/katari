package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureGeometry
import tachiyomi.domain.entry.model.PictureFraming

/**
 * Raises the subtitles [player] draws itself, such as styled ones, above the [bottomControls] while these show, as the
 * app raises those it draws. The lines keep their own distance from the picture's bottom, now from the controls' top.
 *
 * @param area where the picture may be, in the window; empty until laid out. [bottomControls] are in the window too.
 */
@Composable
internal fun DrawnSubtitleRise(
    player: VideoPlayer,
    aspectRatio: Float?,
    framing: PictureFraming,
    area: () -> Rect,
    bottomControls: () -> List<Rect>,
) {
    if (!player.capabilities.drawsSubtitles) return
    val currentArea by rememberUpdatedState(area)
    val currentControls by rememberUpdatedState(bottomControls)
    LaunchedEffect(player, aspectRatio, framing) {
        // A snapshot flow drops repeats, so a still panel sends the player nothing
        snapshotFlow { drawnSubtitleRise(currentArea(), aspectRatio, framing, currentControls()) }
            .collect { player.raiseSubtitles(it.toDouble()) }
    }
}

/** The share of the height the player lays its subtitles over that [controls] reach up, where its lines are. */
private fun drawnSubtitleRise(
    area: Rect,
    aspectRatio: Float?,
    framing: PictureFraming,
    controls: List<Rect>,
): Float {
    if (area.isEmpty) return 0f
    // Lines rest in the middle, so the skip button at the side isn't over them
    val controlsTop = controls
        .filter { area.center.x in it.left..it.right }
        .minOfOrNull { it.top }
        ?: return 0f
    val geometry = aspectRatio?.let { VideoPictureGeometry(area.width, area.height, it) }
    val height = geometry?.takeIf { it.place(framing).scale <= 1f }?.fitHeight ?: area.height
    val bottom = area.center.y + height / 2f
    return ((bottom - controlsTop) / height).coerceIn(0f, 1f)
}
