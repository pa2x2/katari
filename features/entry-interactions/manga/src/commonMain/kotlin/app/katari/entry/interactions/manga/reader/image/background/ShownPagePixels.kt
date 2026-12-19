package app.katari.entry.interactions.manga.reader.image.background

import androidx.compose.ui.geometry.Offset
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.pieces
import app.katari.entry.interactions.manga.reader.image.layout.sourcePoint
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * What [read] makes of [image] as a paged viewer's [layout] shows it, read from the decode it opened with, or null
 * without that decode. The pixels are counted in the image's own pixels, each read from the decoded pixel covering it.
 */
internal fun <T> PageImage.Still.readShownPixels(layout: PageImageLayout, read: (PagePixels) -> T): T? {
    // Paged layouts show one piece
    val piece = layout.pieces(size).first()
    val size = piece.displayedSize
    return readOpened { opened ->
        val pixels = PagePixels(size.width, size.height) { x, y ->
            // The centre of the displayed pixel, so a turned piece lands on the pixel it shows there
            val point = piece.sourcePoint(
                Offset(
                    x + piece.offset.x + HALF_PIXEL,
                    y + piece.offset.y + HALF_PIXEL,
                ),
            )
            opened.argbAt(bounds.left + point.x, bounds.top + point.y)
        }
        read(pixels)
    }
}

private const val HALF_PIXEL = 0.5f
