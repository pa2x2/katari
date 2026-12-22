package app.katari.presentation.kit.progress

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.currentFill
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.SHAPE_CONTRAST
import app.katari.presentation.kit.theme.readableOn

/**
 * A progress bar as wide as the room it is given; without [progress] it runs indeterminately. [progress] is 0..1.
 * [onContainer] marks a bar on a filled container, as for [CircularProgressIndicator].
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
        androidx.compose.material3.LinearProgressIndicator(filling)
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
        androidx.compose.material3.LinearProgressIndicator(progress = progress, modifier = filling)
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
        androidx.compose.material3.CircularProgressIndicator(progress = progress, modifier = sized)
    }
}

private const val ON_CONTAINER_TRACK_ALPHA = 0.24f

/** The expressive wavy bar used for long-running work such as downloads. */
@Composable
fun WavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
) {
    if (circular) {
        CircularWavyProgressIndicator(progress = progress, modifier = modifier)
    } else {
        LinearWavyProgressIndicator(progress = progress, modifier = modifier)
    }
}
