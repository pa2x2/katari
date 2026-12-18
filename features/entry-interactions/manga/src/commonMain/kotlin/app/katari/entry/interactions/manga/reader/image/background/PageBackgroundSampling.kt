package app.katari.entry.interactions.manga.reader.image.background

import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.pieces
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * The background for [image] shown in a paged viewer's [layout], read from the decode it opened with. The rules count
 * margins in the image's own pixels, so they read it at that size. A page without that decode gets white.
 */
internal fun PageImage.Still.chooseBackground(layout: PageImageLayout, besidePage: Boolean): PageBackground {
    val shown = layout.pieces(size).first().displayedSize
    if (shown.width < MIN_PAGE_SIZE || shown.height < MIN_PAGE_SIZE) return PageBackground.Solid(WHITE)
    return readShownPixels(layout) { choosePageBackground(it, besidePage) } ?: PageBackground.Solid(WHITE)
}
