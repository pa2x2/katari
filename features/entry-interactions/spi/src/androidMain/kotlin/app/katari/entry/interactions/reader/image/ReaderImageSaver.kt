package app.katari.entry.interactions.reader.image

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.content.contentValuesOf
import androidx.core.net.toUri
import app.katari.core.image.decode.imageFileFormat
import app.katari.core.image.progressive.ProgressiveImageFormat
import eu.kanade.tachiyomi.util.storage.DiskUtil
import logcat.LogPriority
import okio.IOException
import okio.Source
import okio.buffer
import tachiyomi.core.common.storage.StorageFileNames
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import java.io.File
import java.io.InputStream
import java.time.Instant

/** Saves a reader's picture to the device's Pictures, or to the cache to share it; returns its shareable URI. */
class ReaderImageSaver(
    private val context: Context,
) {

    fun save(image: ReaderImage): Uri {
        val data = { image.open().buffer().inputStream() }
        val type = data().use(::imageFileFormat) ?: throw IllegalArgumentException("Not an image")
        val filename = StorageFileNames.buildValidFilename("${image.name}.${type.fileExtension}")

        return when (val location = image.location) {
            ReaderImageLocation.Cache -> save(data(), ReaderImageLocation.Cache.directory(context), filename)
            is ReaderImageLocation.Pictures -> saveToPictures(image.name, location, type, filename, data)
        }
    }

    private fun save(inputStream: InputStream, directory: File, filename: String): Uri {
        directory.mkdirs()

        val destFile = File(directory, filename)
        inputStream.use { input ->
            destFile.outputStream().use(input::copyTo)
        }

        DiskUtil.scanMedia(context, destFile.toUri())
        return FileProvider.getUriForFile(context, "${context.packageName}.provider", destFile)
    }

    private fun saveToPictures(
        name: String,
        location: ReaderImageLocation.Pictures,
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
            location.relativePath,
        ).joinToString(File.separator)

        val contentValues = contentValuesOf(
            MediaStore.MediaColumns.RELATIVE_PATH to relativePath,
            MediaStore.MediaColumns.DISPLAY_NAME to if (isMimeTypeSupported) name else filename,
            MediaStore.MediaColumns.MIME_TYPE to type.mimeType,
            MediaStore.MediaColumns.DATE_MODIFIED to Instant.now().epochSecond,
        )

        val picture = findUriOrDefault(relativePath, filename) {
            context.contentResolver.insert(pictureDir, contentValues)
                ?: throw IOException(context.stringResource(MR.strings.error_saving_picture))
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
        val normalizedPath = "${path.removeSuffix(File.separator)}${File.separator}"

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf(normalizedPath, filename),
            null,
        ).use { cursor ->
            if (cursor != null && cursor.count >= 1 && cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
        }

        return default()
    }
}

data class ReaderImage(
    val open: () -> Source,
    val name: String,
    val location: ReaderImageLocation,
)

sealed interface ReaderImageLocation {
    @ConsistentCopyVisibility
    data class Pictures private constructor(val relativePath: String) : ReaderImageLocation {
        companion object {
            fun create(relativePath: String = ""): Pictures {
                return Pictures(relativePath)
            }
        }
    }

    data object Cache : ReaderImageLocation {
        fun directory(context: Context): File = File(context.cacheDir, "shared_image")
    }
}
