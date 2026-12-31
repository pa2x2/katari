package app.katari.sync.server.localtitle.download

import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.file.attribute.FileTime
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.inputStream

/**
 * Files of a title in its [folder], where each lies as it does on a device, so that what is unpacked can be put in the
 * local source as it is. A folder of pictures is one again.
 */
internal class TitleZip(private val folder: String, private val files: List<StoredTitleFile>) {
    val downloadName: String get() = "$folder.zip"

    /**
     * Writes the zip as it is made, since a series may be larger than what is free on the server's disk. It suspends
     * while the browser takes what it was sent, so that slow downloads hold none of the threads every request needs.
     */
    suspend fun writeTo(output: ByteWriteChannel) = withContext(Dispatchers.IO) {
        val made = ByteArrayOutputStream()
        val zip = ZipOutputStream(made)
        val chunk = ByteArray(CHUNK_BYTES)

        suspend fun send() {
            output.writeFully(made.toByteArray())
            made.reset()
        }

        suspend fun add(path: String, modifiedAt: Long, content: InputStream) {
            zip.putNextEntry(ZipEntry("$folder/$path").setLastModifiedTime(FileTime.fromMillis(modifiedAt)))
            while (true) {
                val read = content.read(chunk)
                if (read < 0) break
                zip.write(chunk, 0, read)
                send()
            }
            zip.closeEntry()
        }

        zip.use {
            // Videos, pictures and books hardly get smaller
            zip.setLevel(Deflater.NO_COMPRESSION)
            files.forEach { file ->
                if (file.isPictureFolder) {
                    ZipFile(file.content.toFile()).use { pack ->
                        for (picture in pack.entries()) {
                            add("${file.path}/${picture.name}", file.modifiedAt, pack.getInputStream(picture))
                        }
                    }
                } else {
                    file.content.inputStream().use { add(file.path, file.modifiedAt, it) }
                }
            }
        }
        send()
    }

    private companion object {
        const val CHUNK_BYTES = 256 * 1024
    }
}
