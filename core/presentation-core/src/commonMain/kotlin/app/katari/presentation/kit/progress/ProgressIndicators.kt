package app.katari.presentation.kit.progress

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.katari.presentation.kit.surface.currentFill
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.SHAPE_CONTRAST
import app.katari.presentation.kit.theme.readableOn
import app.katari.presentation.kit.theme.steppedToward

/**
 * A progress bar as wide as the room it is given; without [progress] it runs indeterminately. [progress] is 0..1.
 * [onContainer] marks a bar on a filled container, as for [CircularProgressIndicator]. Long work under way, such as a
 * download, takes a [WavyProgressIndicator].
 */
@Composable
fun LinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    onContainer: Boolean = false,
) {
    // Material's bar is otherwise 240 dp, which stops part way across anything wider than a phone
    val filling = modifier.fillMaxWidth()
    if (progress == null) {
        androidx.compose.material3.LinearProgressIndicator(
            modifier = filling,
            trackColor = progressTrack(),
        )
    } else if (onContainer) {
        val color = KatariTheme.colors.primary.readableOn(currentFill(), SHAPE_CONTRAST)
        androidx.compose.material3.LinearProgressIndicator(
            progress = progress,
            modifier = filling,
            color = color,
            trackColor = color.copy(alpha = ON_CONTAINER_TRACK_ALPHA),
            gapSize = KatariTheme.sizes.none,
            drawStopIndicator = {},
        )
    } else {
        androidx.compose.material3.LinearProgressIndicator(
            progress = progress,
            modifier = filling,
            trackColor = progressTrack(),
        )
    }
}

/** How much room a circular indicator takes. [Inline] fits next to text and inside buttons and rows. */
enum class ProgressSize { Inline, Default }

/**
 * A progress ring; without [progress] it spins indeterminately. [progress] is 0..1. [onContainer] marks a ring on a
 * filled container, whose tones would hide the default track; its track is then a tint of the ring's colour.
 */
@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    size: ProgressSize = ProgressSize.Default,
    onContainer: Boolean = false,
) {
    val sized = if (size == ProgressSize.Inline) modifier.size(KatariTheme.sizes.icon) else modifier
    if (progress == null) {
        androidx.compose.material3.CircularProgressIndicator(sized)
    } else if (onContainer) {
        val color = KatariTheme.colors.primary.readableOn(currentFill(), SHAPE_CONTRAST)
        androidx.compose.material3.CircularProgressIndicator(
            progress = progress,
            modifier = sized,
            color = color,
            trackColor = color.copy(alpha = ON_CONTAINER_TRACK_ALPHA),
            gapSize = KatariTheme.sizes.none,
        )
    } else {
        androidx.compose.material3.CircularProgressIndicator(
            progress = progress,
            modifier = sized,
            trackColor = progressTrack(),
        )
    }
}

/** What is still to come: a step off the surface, as the selection colour would read as something picked. */
@Composable
private fun progressTrack(): Color {
    val surface = currentFill()
    val ink = KatariTheme.colors.onSurface
    return remember(surface, ink) { surface.steppedToward(ink, TRACK_CONTRAST) }
}

private const val TRACK_CONTRAST = 1.6
private const val ON_CONTAINER_TRACK_ALPHA = 0.24f

/**
 * The bar of long work under way, such as a download, a library update or a restore. With [progress] (0..1) its wave
 * stands still and is uncovered as the amount grows, so what moves is the work itself; without it the wave travels, as
 * there is nothing else to show that the work goes on. It is as wide as the room it is given. While not [running], such
 * as a paused search for replacements, it lies flat. [onContainer] marks a bar on a filled container, as for
 * [CircularProgressIndicator]. An amount that isn't work under way, such as used storage or how far a chapter is read,
 * and a wait of a moment take a [LinearProgressIndicator].
 */
@Composable
fun WavyProgressIndicator(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    running: Boolean = true,
    onContainer: Boolean = false,
) {
    val filling = modifier.fillMaxWidth()
    if (progress == null) {
        LinearWavyProgressIndicator(
            modifier = filling,
            trackColor = progressTrack(),
            amplitude = if (running && !KatariTheme.reducedMotion) 1f else 0f,
        )
        return
    }
    val fill = rememberProgressFill(progress)
    // Material's own amplitude goes flat near both ends, where running work would look paused
    val amplitude = if (running) 1f else 0f
    if (onContainer) {
        val color = KatariTheme.colors.primary.readableOn(currentFill(), SHAPE_CONTRAST)
        LinearWavyProgressIndicator(
            progress = { fill.value },
            modifier = filling,
            color = color,
            trackColor = color.copy(alpha = ON_CONTAINER_TRACK_ALPHA),
            stopSize = KatariTheme.sizes.none,
            amplitude = { amplitude },
            waveSpeed = KatariTheme.sizes.none,
        )
    } else {
        LinearWavyProgressIndicator(
            progress = { fill.value },
            modifier = filling,
            trackColor = progressTrack(),
            amplitude = { amplitude },
            waveSpeed = KatariTheme.sizes.none,
        )
    }
}
