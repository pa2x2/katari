package app.katari.android.picture

import android.app.Application
import android.content.ContentUris
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.contentValuesOf
import app.katari.core.image.decode.imageFileFormat
import app.katari.core.image.progressive.ProgressiveImageFormat
import app.katari.core.platform.picture.ExportedPicture
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.storage.getUriCompat
import logcat.LogPriority
import okio.IOException
import okio.buffer
import tachiyomi.core.common.storage.StorageFileNames
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import java.io.File
import java.io.InputStream
import kotlin.time.Clock

/** Writes pictures leaving the app as files other apps can open by the URI returned. */
@Inject
class PictureFiles(private val context: Application) {

    /** Saves [picture] to the device's Pictures, in the app's folder or in [folder] inside it. */
    fun savePicture(picture: ExportedPicture, folder: String?): Uri {
        val type = picture.fileType()
        return saveToPictures(picture.name, folder.orEmpty(), type, picture.fileName(type), picture::openStream)
    }

    /**
     * Copies [picture] into the cache to hand it to another app, as it may come from inside an archive or a book with
     * no file of its own; only the last one is kept.
     */
    fun cachePicture(picture: ExportedPicture): Uri {
        val directory = File(context.cacheDir, "shared_image")
        directory.deleteRecursively()
        directory.mkdirs()
        val file = File(directory, picture.fileName(picture.fileType()))
        picture.openStream().use { input -> file.outputStream().use(input::copyTo) }
        return file.getUriCompat(context)
    }

    private fun ExportedPicture.fileType(): ProgressiveImageFormat =
        openStream().use(::imageFileFormat) ?: throw IllegalArgumentException("Not an image")

    private fun ExportedPicture.fileName(type: ProgressiveImageFormat): String =
        StorageFileNames.buildValidFilename("$name.${type.fileExtension}")

    private fun saveToPictures(
        name: String,
        folder: String,
        type: ProgressiveImageFormat,
        filename: String,
        data: () -> InputStream,
    ): Uri {
        val isMimeTypeSupported = MimeTypeMap.getSingleton().hasMimeType(type.mimeType)

        val pictureDir = if (isMimeTypeSupported) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

        val relativePath = listOf(
            if (isMimeTypeSupported) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOCUMENTS,
            context.stringResource(MR.strings.app_name),
            folder,
        ).joinToString(File.separator)

        val contentValues = contentValuesOf(
            MediaStore.MediaColumns.RELATIVE_PATH to relativePath,
            MediaStore.MediaColumns.DISPLAY_NAME to if (isMimeTypeSupported) name else filename,
            MediaStore.MediaColumns.MIME_TYPE to type.mimeType,
            MediaStore.MediaColumns.DATE_MODIFIED to Clock.System.now().epochSeconds,
        )

        val picture = findUriOrDefault(relativePath, filename) {
            context.contentResolver.insert(
                pictureDir,
                contentValues,
            ) ?: throw IOException(context.stringResource(MR.strings.error_saving_picture))
        }

        try {
            data().use { input ->
                context.contentResolver.openOutputStream(picture, "w").use { output ->
                    input.copyTo(output!!)
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            throw IOException(context.stringResource(MR.strings.error_saving_picture))
        }

        DiskUtil.scanMedia(context, picture)

        return picture
    }

    private fun findUriOrDefault(path: String, filename: String, default: () -> Uri): Uri {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )

        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?"

        // Need to make sure it ends with the separator
        val normalizedPath = "${path.removeSuffix(File.separator)}${File.separator}"

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf(normalizedPath, filename),
            null,
        ).use { cursor ->
            if (cursor != null && cursor.count >= 1) {
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                }
            }
        }

        return default()
    }
}

private fun ExportedPicture.openStream(): InputStream = open().buffer().inputStream()
