package eu.kanade.tachiyomi.ui.entry.cover

import app.katari.core.image.encode.writeJpeg
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.size.Size
import coil3.toBitmap
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.coil.ImageLoaderPlatform
import eu.kanade.tachiyomi.data.coil.argbPixels
import eu.kanade.tachiyomi.data.coil.readableOnCpu
import okio.Buffer
import okio.IOException
import okio.Source
import tachiyomi.core.common.util.lang.withIOContext

/** Makes JPEG files of the pictures the cover viewer shows, for saving and sharing them. */
@Inject
class CoverPictureFiles(
    private val imageLoader: ImageLoader,
    private val platform: ImageLoaderPlatform,
) {
    /** Opens the file of the picture [data] is the image loader's model of. Throws when it can't be loaded. */
    suspend fun jpeg(data: Any): () -> Source {
        val request = ImageRequest.Builder(platform.context)
            .data(data)
            .size(Size.ORIGINAL)
            .readableOnCpu()
            .build()
        val file = withIOContext {
            val bitmap = imageLoader.execute(request).image?.toBitmap() ?: throw IOException("The image didn't load")
            Buffer().also { writeJpeg(bitmap.width, bitmap.height, bitmap.argbPixels(), QUALITY, it.outputStream()) }
        }
        return file::copy
    }

    private companion object {
        const val QUALITY = 100
    }
}
