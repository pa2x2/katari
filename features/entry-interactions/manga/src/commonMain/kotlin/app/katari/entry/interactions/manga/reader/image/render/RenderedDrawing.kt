package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.toOffset
import app.katari.entry.interactions.manga.reader.image.tiles.clipToWholePixels

/** Draws [regions] in the pixels of the page they were rendered from, each only within what it shows. */
internal fun DrawScope.drawRendered(regions: Iterable<RenderedRegion>, paint: Paint) {
    regions.forEach { region ->
        val shown = region.shown
        translate(shown.left.toFloat(), shown.top.toFloat()) {
            clipToWholePixels(shown.width.toFloat(), shown.height.toFloat()) {
                val offset = (region.pixelsOrigin - shown.topLeft).toOffset()
                drawIntoCanvas { it.drawImage(region.image, offset, paint) }
            }
        }
    }
}

/** Draws [page] stretched over the draw area, one to one unless it was too large to render at its size on screen. */
internal fun DrawScope.drawRendered(page: RenderedPage, paint: Paint) {
    scale(size.width / page.size.width, size.height / page.size.height, Offset.Zero) { drawRendered(page.bands, paint) }
}
