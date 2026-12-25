package app.katari.entry.interactions.manga.reader.image.layout

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Draws [bitmap], all of an image of [imageSize], in [layout], stretched over the composable's size. The bitmap may be
 * decoded smaller than the image, as animation frames and progressive previews are to bound their memory. [bounds] is
 * the part of the image laid out, all of it unless its borders are cropped.
 */
@Composable
internal fun PageBitmap(
    bitmap: ImageBitmap,
    imageSize: IntSize,
    layout: PageImageLayout,
    modifier: Modifier = Modifier,
    bounds: IntRect = IntRect(IntOffset.Zero, imageSize),
) {
    val pieces = remember(bounds, layout) { layout.pieces(bounds.size) }
    val displayedSize = remember(bounds, layout) { layout.displayedSize(bounds.size) }
    val paint = rememberPageImagePaint()
    Canvas(modifier) {
        if (displayedSize.width <= 0 || displayedSize.height <= 0 || imageSize.width <= 0) return@Canvas
        val bitmapScale = bitmap.width.toFloat() / imageSize.width
        scale(size.width / displayedSize.width, size.height / displayedSize.height, Offset.Zero) {
            pieces.forEach { piece ->
                val srcOffset = IntOffset(
                    ((bounds.left + piece.source.left) * bitmapScale).roundToInt(),
                    ((bounds.top + piece.source.top) * bitmapScale).roundToInt(),
                )
                val srcSize = IntSize(
                    (piece.source.width * bitmapScale).roundToInt().coerceAtMost(bitmap.width - srcOffset.x),
                    (piece.source.height * bitmapScale).roundToInt().coerceAtMost(bitmap.height - srcOffset.y),
                )
                inPiece(piece) {
                    drawIntoCanvas { canvas ->
                        canvas.drawImageRect(bitmap, srcOffset, srcSize, IntOffset.Zero, piece.source.size, paint)
                    }
                }
            }
        }
    }
}
