package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import app.katari.core.image.draw.ImageScalingFilter
import app.katari.entry.interactions.manga.reader.image.layout.PageImagePiece
import app.katari.entry.interactions.manga.reader.image.layout.inPiece

/**
 * Draws decoded [tiles] of an image through its layout [pieces], in the displayed image's pixels. Coarse tiles go
 * first, so sharper ones cover them where both are decoded, and each piece shows only its own part of a tile. The tiles
 * are scaled with [filter], or with [paint] while it is null.
 */
internal fun DrawScope.drawTiles(
    pieces: List<PageImagePiece>,
    tiles: Map<PageTile, DecodedTile>,
    paint: Paint,
    filter: ImageScalingFilter?,
) {
    val ordered = tiles.entries.sortedByDescending { it.key.sampleSize }
    pieces.forEach { piece ->
        inPiece(piece) {
            clipToWholePixels(piece.source.width.toFloat(), piece.source.height.toFloat()) {
                ordered.forEach { (tile, decoded) ->
                    if (piece.source.overlaps(tile.region)) {
                        val offset = tile.region.topLeft - piece.source.topLeft
                        translate(offset.x.toFloat(), offset.y.toFloat()) {
                            // Each tile shows only its own region, so its border of neighbours never covers theirs
                            clipToWholePixels(tile.region.width.toFloat(), tile.region.height.toFloat()) {
                                drawTile(decoded, tile.region, paint, filter)
                            }
                        }
                    }
                }
            }
        }
    }
}

// In the coordinates of the tile's region, which starts at its top-left corner
private fun DrawScope.drawTile(
    decoded: DecodedTile,
    region: IntRect,
    paint: Paint,
    filter: ImageScalingFilter?,
) {
    val covered = decoded.covered
    val origin = covered.topLeft - region.topLeft.toOffset()
    val texelsPerUnit = Size(decoded.image.width / covered.width, decoded.image.height / covered.height)
    if (filter != null) {
        filter.draw(this, decoded.image, origin, texelsPerUnit, region.size.toSize())
    } else {
        translate(origin.x, origin.y) {
            scale(1f / texelsPerUnit.width, 1f / texelsPerUnit.height, Offset.Zero) {
                drawIntoCanvas { it.drawImage(decoded.image, Offset.Zero, paint) }
            }
        }
    }
}
