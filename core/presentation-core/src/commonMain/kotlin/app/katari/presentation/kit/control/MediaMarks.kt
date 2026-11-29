package app.katari.presentation.kit.control

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme

/** A part of the video that can be skipped, such as an intro or credits, from [start] to [end], fractions of the whole. */
@Immutable
data class MediaMarkedSpan(val start: Float, val end: Float)

/**
 * A still bar the length of a video that shows only its marked [spans], tinted as on the [MediaTimeline], such as the
 * intro and credits times a service has for an episode. [setAside] parts are greyed, such as an intro the service found
 * but another service's times are used for.
 */
@Composable
fun MediaMarksLine(
    spans: List<MediaMarkedSpan>,
    modifier: Modifier = Modifier,
    setAside: List<MediaMarkedSpan> = emptyList(),
) {
    val colors = KatariTheme.colors
    Canvas(
        modifier
            .fillMaxWidth()
            .height(MARKS_LINE_HEIGHT)
            .clip(KatariTheme.shapes.full)
            .background(colors.outlineVariant),
    ) {
        val draw = { span: MediaMarkedSpan, color: Color ->
            val left = size.width * span.start.coerceIn(0f, 1f)
            // A few seconds of a long film would be too thin to see.
            val width = (size.width * span.end.coerceIn(0f, 1f) - left).coerceAtLeast(size.height)
            drawRect(color, Offset(left, 0f), Size(width, size.height))
        }
        setAside.forEach { draw(it, colors.outline) }
        spans.forEach { draw(it, colors.mediaMark) }
    }
}

private val MARKS_LINE_HEIGHT = 6.dp
