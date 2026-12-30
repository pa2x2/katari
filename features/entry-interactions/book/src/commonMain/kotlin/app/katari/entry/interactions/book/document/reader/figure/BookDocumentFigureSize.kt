package app.katari.entry.interactions.book.document.reader.figure

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import app.katari.entry.interactions.book.document.model.BookDocumentImageLength
import app.katari.entry.interactions.book.document.model.BookDocumentImageSize
import app.katari.entry.interactions.book.document.resource.ProseImageHeader
import kotlin.math.roundToInt

/**
 * The pixels a picture takes in a row [availableWidth] wide: the size the book gives it, or else its own, where one of
 * its pixels is one density-independent pixel as in a browser. It keeps its proportions, and never gets wider than the
 * row or taller than twice the row's width. [emPx] is the reader's em.
 */
internal fun BookDocumentImageSize.displaySize(
    header: ProseImageHeader,
    availableWidth: Int,
    emPx: Float,
    density: Density,
): IntSize {
    val maxDisplayHeight = availableWidth * MAX_HEIGHT_TO_WIDTH
    val (ownWidth, ownHeight) = when (header) {
        is ProseImageHeader.Raster -> header.width.toFloat() to header.height.toFloat()
        // A vector image fills what it leaves undeclared
        is ProseImageHeader.Vector ->
            (header.width ?: (availableWidth / density.density)) to
                (header.height ?: (maxDisplayHeight / density.density))
    }.let { (width, height) -> width * density.density to height * density.density }
    fun BookDocumentImageLength.px(): Float = toPx(availableWidth, emPx, density)
    val declared =
        listOfNotNull(width?.let { it.px() / ownWidth }, height?.let { it.px() / ownHeight }).minOrNull() ?: 1f
    val limits = listOfNotNull(
        maxWidth?.let { it.px() / ownWidth },
        maxHeight?.let { it.px() / ownHeight },
        availableWidth / ownWidth,
        maxDisplayHeight / ownHeight,
    )
    val scale = minOf(declared, limits.min())
    return IntSize(
        (ownWidth * scale).roundToInt().coerceIn(1, availableWidth),
        (ownHeight * scale).roundToInt().coerceAtLeast(1),
    )
}

internal fun BookDocumentImageLength.toPx(availableWidth: Int, emPx: Float, density: Density): Float = when (this) {
    is BookDocumentImageLength.Dp -> value * density.density
    is BookDocumentImageLength.Em -> value * emPx
    is BookDocumentImageLength.Fraction -> value * availableWidth
}

private const val MAX_HEIGHT_TO_WIDTH = 2
