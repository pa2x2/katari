package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.unit.IntRect

/**
 * Where a tiled page is seen: [visible] is the part of the page's own layout box on screen, in the box's pixels, and
 * [zoom] how far the viewer magnifies the box.
 */
internal data class PageImageView(val visible: IntRect, val zoom: Float)
