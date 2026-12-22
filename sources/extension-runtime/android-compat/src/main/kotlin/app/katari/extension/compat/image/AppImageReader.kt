package app.katari.extension.compat.image

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.argbPixels
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.core.image.release
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOException
import javax.imageio.ImageReadParam
import javax.imageio.ImageReader
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadata
import javax.imageio.spi.ImageReaderSpi
import javax.imageio.stream.ImageInputStream

/** Reads an image, or the first frame of an animated one, with the app's decoder. */
internal class AppImageReader(spi: ImageReaderSpi) : ImageReader(spi) {
    private var opened: ImageRegionDecoder? = null

    override fun getNumImages(allowSearch: Boolean): Int = 1

    override fun getWidth(imageIndex: Int): Int = decoder(imageIndex).width

    override fun getHeight(imageIndex: Int): Int = decoder(imageIndex).height

    override fun getImageTypes(imageIndex: Int): Iterator<ImageTypeSpecifier> =
        listOf(ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_ARGB)).iterator()

    override fun getStreamMetadata(): IIOMetadata? = null

    override fun getImageMetadata(imageIndex: Int): IIOMetadata? = null

    override fun read(imageIndex: Int, param: ImageReadParam?): BufferedImage {
        val decoder = decoder(imageIndex)
        val pixels = decoder.decode(IntRect(0, 0, decoder.width, decoder.height), sampleSize = 1)
            ?: throw IIOException("The image is damaged")
        val image = BufferedImage(pixels.pixelWidth, pixels.pixelHeight, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, image.width, image.height, pixels.argbPixels(), 0, image.width)
        pixels.release()
        return image
    }

    private fun decoder(imageIndex: Int): ImageRegionDecoder {
        if (imageIndex != 0) throw IndexOutOfBoundsException("Only the first image can be read")
        return opened ?: openDecoder().also { opened = it }
    }

    private fun openDecoder(): ImageRegionDecoder {
        val stream = checkNotNull(input) { "No input set" } as ImageInputStream
        val encoded = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            encoded.write(buffer, 0, count)
        }
        return ImageRegionDecoder.open(ByteArrayInputStream(encoded.toByteArray()))
            ?: throw IIOException("The app's decoder can't open the image")
    }

    override fun setInput(input: Any?, seekForwardOnly: Boolean, ignoreMetadata: Boolean) {
        closeDecoder()
        super.setInput(input, seekForwardOnly, ignoreMetadata)
    }

    override fun dispose() = closeDecoder()

    private fun closeDecoder() {
        opened?.close()
        opened = null
    }
}
