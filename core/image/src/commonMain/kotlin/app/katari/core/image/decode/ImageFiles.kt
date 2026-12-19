package app.katari.core.image.decode

import app.katari.core.image.progressive.ProgressiveImageFormat
import java.io.IOException
import java.io.InputStream

/** Whether [name] is an image's, by its extension or else by the first bytes of what [openStream] opens. */
fun isImageFile(name: String?, openStream: (() -> InputStream)? = null): Boolean {
    if (name == null) return false

    val extension = name.substringAfterLast('.')
    return ProgressiveImageFormat.entries.any { it.fileExtension == extension } ||
        openStream?.let { open -> open().use(::imageFileFormat) } != null
}

/** The format of the image whose first bytes [stream] reads, or `null` when they aren't an image's. */
fun imageFileFormat(stream: InputStream): ProgressiveImageFormat? {
    val header = try {
        stream.readHeader()
    } catch (_: IOException) {
        return null
    }
    if (header.isEmpty()) return null
    return detectImageType(header)?.format
}

/** The extension for an image of type [mime], or else of what [openStream] opens, or `jpg` when neither tells. */
fun imageFileExtension(mime: String?, openStream: () -> InputStream): String {
    val format = ProgressiveImageFormat.entries.firstOrNull { it.mimeType == mime }
        ?: openStream().use(::imageFileFormat)
    return format?.fileExtension ?: "jpg"
}

// InputStream.readNBytes needs Android 13.
private fun InputStream.readHeader(): ByteArray {
    val header = ByteArray(IMAGE_FILE_HEADER_BYTES)
    var length = 0
    while (length < header.size) {
        val read = read(header, length, header.size - length)
        if (read == -1) break
        length += read
    }
    return header.copyOf(length)
}

private const val IMAGE_FILE_HEADER_BYTES = 4 * 1_024
