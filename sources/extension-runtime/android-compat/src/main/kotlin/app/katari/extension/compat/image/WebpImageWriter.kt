package app.katari.extension.compat.image

import app.katari.core.image.encode.writeLossy
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageTypeSpecifier
import javax.imageio.ImageWriteParam
import javax.imageio.ImageWriter
import javax.imageio.metadata.IIOMetadata
import javax.imageio.spi.ImageWriterSpi
import javax.imageio.stream.ImageOutputStream
import kotlin.math.roundToInt

/** Writes lossy WebP, or PNG for an image larger than WebP holds. */
internal class WebpImageWriter(spi: ImageWriterSpi) : ImageWriter(spi) {
    override fun getDefaultWriteParam(): ImageWriteParam = object : ImageWriteParam(locale) {
        init {
            canWriteCompressed = true
        }
    }

    override fun write(streamMetadata: IIOMetadata?, image: IIOImage, param: ImageWriteParam?) {
        val pixels = image.renderedImage as BufferedImage
        val quality = param?.takeIf { it.compressionMode == ImageWriteParam.MODE_EXPLICIT }?.compressionQuality ?: 1f
        val encoded = ByteArrayOutputStream()
        writeLossy(
            width = pixels.width,
            height = pixels.height,
            argb = pixels.getRGB(0, 0, pixels.width, pixels.height, null, 0, pixels.width),
            quality = (quality * 100).roundToInt(),
            output = encoded,
        )
        (output as ImageOutputStream).write(encoded.toByteArray())
    }

    override fun getDefaultStreamMetadata(param: ImageWriteParam?): IIOMetadata? = null

    override fun getDefaultImageMetadata(imageType: ImageTypeSpecifier, param: ImageWriteParam?): IIOMetadata? = null

    override fun convertStreamMetadata(inData: IIOMetadata, param: ImageWriteParam?): IIOMetadata? = null

    override fun convertImageMetadata(
        inData: IIOMetadata,
        imageType: ImageTypeSpecifier,
        param: ImageWriteParam?,
    ): IIOMetadata? = null
}
