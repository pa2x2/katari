package app.katari.entry.interactions.manga.reader.image.enhancement

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.entry.interactions.manga.reader.image.model.toModelBitmap
import app.katari.model.image.ImageContentKey
import app.katari.model.image.ImageRect
import app.katari.model.image.ImageSize
import app.katari.model.image.ModelBitmap
import app.katari.model.image.ModelImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A page file whole and in its own colours, as enhancement reads it: the result is converted to the screen's profile
 * once when drawn, and kept for every way the page is cropped. Owns [decoder] until closed.
 */
internal class PageFileImage(
    private val decoder: ImageRegionDecoder,
    override val key: ImageContentKey,
) : ModelImage,
    AutoCloseable {
    override val size = ImageSize(decoder.width, decoder.height)

    override suspend fun decodeRegion(region: ImageRect, sampleSize: Int): ModelBitmap =
        withContext(Dispatchers.Default) {
            val decoded = synchronized(decoder) {
                decoder.decode(IntRect(region.left, region.top, region.right, region.bottom), sampleSize)
            } ?: error("Page region $region could not be decoded")
            decoded.toModelBitmap()
        }

    override fun close() = synchronized(decoder) { decoder.close() }
}
