package app.katari.enhancement.ui.compare

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.draw.ImageScalingFilter
import app.katari.core.image.draw.sharpeningEffect
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.MediaDirection
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * [before] beside [after] over the same picture, split where the divider is dragged or tapped: [before] drawn plainly
 * on its side, [after] scaled up with [afterFilter] and sharpened by [sharpening] (0 to 1) on the other. The sides are left and right in every language.
 */
@Composable
fun ImageCompare(
    before: ImageBitmap,
    after: ImageBitmap,
    afterFilter: ImageScalingFilter?,
    sharpening: Float,
    modifier: Modifier = Modifier,
) {
    var split by rememberSaveable { mutableFloatStateOf(0.5f) }
    val sharpened = remember(sharpening) { sharpeningEffect(sharpening) }
    val markColor = KatariTheme.markup.mark
    val lineWidth = KatariTheme.spacing.xxs
    val handleRadius = KatariTheme.sizes.iconSmall / 2
    Box(
        modifier = modifier
            .aspectRatio(before.width.toFloat() / before.height)
            .clipToBounds()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    split = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { split = (it.x / size.width).coerceIn(0f, 1f) }
            },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { renderEffect = sharpened }) {
            if (afterFilter != null) {
                val texelsPerUnit = Size(after.width / size.width, after.height / size.height)
                afterFilter.draw(this, after, Offset.Zero, texelsPerUnit, size)
            } else {
                drawImage(after, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = PLAIN)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width * split
            clipRect(right = x) {
                drawImage(before, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = PLAIN)
            }
            drawLine(markColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = lineWidth.toPx())
            drawCircle(markColor, radius = handleRadius.toPx(), center = Offset(x, size.height / 2))
        }
        MediaDirection {
            SideLabel(stringResource(MR.strings.image_compare_before), Modifier.align(Alignment.BottomStart))
            SideLabel(stringResource(MR.strings.image_compare_after), Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun SideLabel(text: String, modifier: Modifier) {
    OverlayPill(modifier.padding(KatariTheme.spacing.s)) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.s, vertical = KatariTheme.spacing.xxs),
            role = TextRole.Label,
        )
    }
}

// Bilinear, as pages scale without a filter
private val PLAIN = FilterQuality.Low
