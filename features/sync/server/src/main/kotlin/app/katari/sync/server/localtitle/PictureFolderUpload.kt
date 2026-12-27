package app.katari.sync.server.localtitle

import app.katari.localtitle.chapter.PictureFolder
import app.katari.sync.records.file.isPlainFileName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.nio.file.Path
import kotlin.io.path.fileSize
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream

/**
 * How the web page sends a folder of pictures as one upload: the names and sizes of its files as JSON, after the length
 * of that in 4 bytes, big-endian, and then what is in each, one after the other. The server makes the pack of it that a
 * device would make of the folder ([PictureFolder]).
 */
internal object PictureFolderUpload {
    @Serializable
    private class Picture(val name: String, val size: Int)

    /** @throws IllegalArgumentException for an upload that isn't one of a folder. */
    fun pack(upload: Path, pack: Path) {
        val (pictures, start) = DataInputStream(upload.inputStream()).use { input ->
            val length = input.readInt()
            require(length in 1..MAX_LIST_BYTES) { "Not a list of pictures" }
            Json.decodeFromString<List<Picture>>(input.readNBytes(length).decodeToString()) to Int.SIZE_BYTES + length
        }
        require(pictures.all { isPlainFileName(it.name) && it.size >= 0 }) { "Not pictures of one folder" }
        require(start + pictures.sumOf { it.size.toLong() } == upload.fileSize()) { "Not all pictures came" }
        var offset = start.toLong()
        val files = pictures.map { picture ->
            val from = offset
            offset += picture.size
            PictureFolder.PackedFile(picture.name) { upload.read(from, picture.size).inputStream() }
        }
        pack.outputStream().buffered().use { PictureFolder.pack(files, it) }
    }

    private fun Path.read(from: Long, size: Int): ByteArray = inputStream().use { input ->
        input.skipNBytes(from)
        input.readNBytes(size)
    }

    private const val MAX_LIST_BYTES = 16 * 1024 * 1024
}
