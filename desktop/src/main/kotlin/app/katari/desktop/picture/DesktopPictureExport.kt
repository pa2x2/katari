package app.katari.desktop.picture

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.IntRect
import app.katari.core.image.asImageBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.decode.detectImageType
import app.katari.core.image.progressive.ProgressiveImageFormat
import app.katari.core.image.release
import app.katari.core.platform.picture.ExportedPicture
import app.katari.core.platform.picture.PictureExport
import app.katari.desktop.clipboard.AwtImageClipboard
import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.Inject
import okio.buffer
import tachiyomi.core.common.storage.StorageFileNames
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.app_name
import tachiyomi.i18n.localized.stringResource
import java.io.IOException
import java.nio.file.Files

/**
 * Saves into a folder named after the app in the user's pictures folder, as Android saves to Pictures. The app shows
 * that a picture was saved itself, so the desktop's notifications aren't used for it. Copy decodes the picture, the
 * first frame of an animated one, onto the clipboard.
 */
@Inject
class DesktopPictureExport(
    private val directories: DesktopDirectories,
    private val clipboard: AwtImageClipboard,
) : PictureExport {
    override val offersSaving: Boolean get() = directories.pictures != null

    override suspend fun save(picture: ExportedPicture, folder: String?, notifies: Boolean) {
        val pictures = checkNotNull(directories.pictures) { "No pictures folder to save into" }
        withIOContext {
            val bytes = picture.open().buffer().use { it.readByteArray() }
            val type = detectImageType(bytes.copyOf(minOf(bytes.size, TYPE_HEADER_BYTES)))
                ?: throw IOException("Not an image")
            var directory = pictures.resolve(stringResource(MR.strings.app_name))
            if (!folder.isNullOrEmpty()) directory = directory.resolve(folder)
            Files.createDirectories(directory)
            val extension = if (type.format == ProgressiveImageFormat.JPEG) "jpg" else type.format.name.lowercase()
            val file = StorageFileNames.buildValidFilename("${picture.name}.$extension")
            Files.write(directory.resolve(file), bytes)
        }
    }

    override suspend fun copy(picture: ExportedPicture) {
        val awt = withIOContext {
            val decoder =
                ImageRegionDecoder.open(picture.open().buffer().inputStream())
                    ?: throw IOException("The image couldn't be decoded")
            decoder.use {
                val bitmap = it.decode(IntRect(0, 0, it.width, it.height), sampleSize = 1)
                    ?: throw IOException("The image couldn't be decoded")
                try {
                    bitmap.asImageBitmap().toAwtImage()
                } finally {
                    bitmap.release()
                }
            }
        }
        clipboard.copy(awt)
    }
}

// Enough of the file for the decoder to tell its format
private const val TYPE_HEADER_BYTES = 64 * 1024
