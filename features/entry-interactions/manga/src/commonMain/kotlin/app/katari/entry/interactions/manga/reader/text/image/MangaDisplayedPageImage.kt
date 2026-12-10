package app.katari.entry.interactions.manga.reader.text.image

import androidx.compose.ui.unit.IntRect
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.text.geometry.MangaDisplayedPageGeometry
import app.katari.text.recognition.api.image.ImageContentKey
import app.katari.text.recognition.api.image.ImageRect
import app.katari.text.recognition.api.image.ImageSize
import app.katari.text.recognition.api.image.TextRecognitionBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A still page image as text features read it, through a share of its decoder. For a page the reader shows, that is
 * the viewer's own decoder: recognized regions are in the coordinates of the image the viewer draws its pieces from,
 * and the page file, which may have left the page cache since the page opened, is not read again.
 */
internal class MangaDisplayedPageImage private constructor(
    private val share: PageImage.Still.Share,
    cropBorders: Boolean,
) : DisplayedPageImage {
    override val key = ImageContentKey(share.image.fileHash + if (cropBorders) CROPPED_SUFFIX else "")

    override val size = ImageSize(share.image.size.width, share.image.size.height)

    override val geometry = MangaDisplayedPageGeometry(
        shown = share.image.bounds.let { ImageRect(it.left, it.top, it.right, it.bottom) },
    )

    override val rawContent = ImageContentKey(share.image.fileHash)

    override suspend fun decodeRegion(region: ImageRect, sampleSize: Int): TextRecognitionBitmap =
        withContext(Dispatchers.Default) {
            val decoded = share.decode(IntRect(region.left, region.top, region.right, region.bottom), sampleSize)
                ?: error("Page region $region could not be decoded")
            decoded.toTextRecognitionBitmap()
        }

    override fun close() = share.close()

    companion object {
        /**
         * [image], opened without its borders when [cropBorders] says so, as text features read it until closed; null
         * once the image's decoder is freed.
         */
        fun share(image: PageImage.Still, cropBorders: Boolean): MangaDisplayedPageImage? =
            image.share()?.let { MangaDisplayedPageImage(it, cropBorders) }

        private const val CROPPED_SUFFIX = ":cropped"
    }
}
