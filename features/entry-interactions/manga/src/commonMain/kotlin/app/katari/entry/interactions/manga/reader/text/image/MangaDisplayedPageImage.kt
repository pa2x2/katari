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
 * and the page file, which may have left the page cache since the page opened, is not read again. Its pixels are
 * therefore converted to the screen's colour profile when the user set one, unlike a page translated in the
 * background; the conversion keeps the page's text and its contrast, so recognition results are keyed by the file
 * alone and serve both.
 */
internal class MangaDisplayedPageImage private constructor(
    private val share: PageImage.Still.Share,
    cropBorders: Boolean,
    override val rawContent: ImageContentKey,
) : DisplayedPageImage {
    override val key = ImageContentKey(rawContent.value + if (cropBorders) CROPPED_SUFFIX else "")

    override val size = ImageSize(share.size.width, share.size.height)

    override val geometry = MangaDisplayedPageGeometry(
        shown = share.bounds.let { ImageRect(it.left, it.top, it.right, it.bottom) },
    )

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
         * once the viewer has closed the image.
         */
        suspend fun share(image: PageImage.Still, cropBorders: Boolean): MangaDisplayedPageImage? {
            val share = image.share() ?: return null
            return try {
                MangaDisplayedPageImage(share, cropBorders, share.fileContent())
            } catch (error: Throwable) {
                share.close()
                throw error
            }
        }

        private const val CROPPED_SUFFIX = ":cropped"
    }
}
