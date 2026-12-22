package app.katari.extension.compat.image

import app.katari.core.image.decode.detectImageType
import app.katari.core.image.progressive.ProgressiveImageFormat
import java.util.Locale
import javax.imageio.ImageReader
import javax.imageio.spi.ImageReaderSpi
import javax.imageio.stream.ImageInputStream

/**
 * Offers ImageIO the app's decoder for one [format] no other reader knows. ImageIO finds each format's class through
 * `META-INF/services`, and the stand-in `BitmapFactory` reports the class's type as the image's.
 */
abstract class AppImageReaderSpi internal constructor(private val format: ProgressiveImageFormat) :
    ImageReaderSpi(
        VENDOR,
        VERSION,
        arrayOf(format.fileExtension),
        arrayOf(format.fileExtension),
        arrayOf(format.mimeType),
        AppImageReader::class.java.name,
        arrayOf(ImageInputStream::class.java),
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
    override fun canDecodeInput(source: Any): Boolean {
        if (source !is ImageInputStream) return false
        val header = ByteArray(HEADER_BYTES)
        source.mark()
        val count = try {
            source.read(header)
        } finally {
            source.reset()
        }
        return count > 0 && detectImageType(header.copyOf(count))?.format == format
    }

    override fun createReaderInstance(extension: Any?): ImageReader = AppImageReader(this)

    override fun getDescription(locale: Locale?): String = "Katari's ${format.name} reader"
}

class AvifImageReaderSpi : AppImageReaderSpi(ProgressiveImageFormat.AVIF)

class HeifImageReaderSpi : AppImageReaderSpi(ProgressiveImageFormat.HEIF)

class JxlImageReaderSpi : AppImageReaderSpi(ProgressiveImageFormat.JXL)

internal const val VENDOR = "Katari"
internal const val VERSION = "1"

private const val HEADER_BYTES = 4 * 1024
