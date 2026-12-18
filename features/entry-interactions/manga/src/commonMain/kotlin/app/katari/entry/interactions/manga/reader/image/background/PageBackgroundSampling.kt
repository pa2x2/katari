package app.katari.entry.interactions.manga.reader.image.background

import androidx.compose.ui.geometry.Offset
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.pieces
import app.katari.entry.interactions.manga.reader.image.layout.sourcePoint
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * The background for [image] shown in a paged viewer's [layout], read from the decode it opened with. The rules count
 * margins in the image's own pixels, so they read it at that size, each point from the decoded pixel that covers it. A
 * page without that decode gets white.
 */
internal fun PageImage.Still.chooseBackground(layout: PageImageLayout, besidePage: Boolean): PageBackground {
    // Paged layouts show one piece
    val piece = layout.pieces(size).first()
    val size = piece.displayedSize
    if (size.width < MIN_PAGE_SIZE || size.height < MIN_PAGE_SIZE) return PageBackground.Solid(WHITE)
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
        choosePageBackground(pixels, besidePage)
    } ?: PageBackground.Solid(WHITE)
}

private const val HALF_PIXEL = 0.5f
