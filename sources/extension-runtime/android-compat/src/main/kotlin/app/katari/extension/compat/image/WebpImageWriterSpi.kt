package app.katari.extension.compat.image

import java.util.Locale
import javax.imageio.ImageTypeSpecifier
import javax.imageio.ImageWriter
import javax.imageio.spi.ImageWriterSpi
import javax.imageio.stream.ImageOutputStream

/** Offers ImageIO, which has no WebP writer, the app's encoder. ImageIO finds it through `META-INF/services`. */
class WebpImageWriterSpi :
    ImageWriterSpi(
        VENDOR,
        VERSION,
        arrayOf("webp"),
        arrayOf("webp"),
        arrayOf("image/webp"),
        WebpImageWriter::class.java.name,
        arrayOf(ImageOutputStream::class.java),
        null,
        false,
        null,
        null,
        null,
        null,
        false,
        null,
        null,
        null,
        null,
    ) {
    override fun canEncodeImage(type: ImageTypeSpecifier): Boolean = true

    override fun createWriterInstance(extension: Any?): ImageWriter = WebpImageWriter(this)

    override fun getDescription(locale: Locale?): String = "Katari's WebP writer"
}
