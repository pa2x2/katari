package app.katari.sync.server.localtitle

import app.katari.localtitle.chapter.PictureFolder
import app.katari.sync.records.file.isPlainFileName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.OutputStream
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.io.path.fileSize
import kotlin.io.path.inputStream

/**
 * How the web page sends a folder of pictures as one upload: the names and sizes of its files as JSON, after the length
 * of that in 4 bytes, big-endian, and then what is in each, one after the other. The server makes the pack of it that a
 * device would make of the folder ([PictureFolder]).
 */
internal object PictureFolderUpload {
    @Serializable
    private class Picture(val name: String, val size: Int)

    /**
     * Writes to [pack] the pictures in [upload] with those in [stored], the pack of the chapter they are added to; a
     * new picture takes the place of the one with its name.
     *
     * @throws IllegalArgumentException for an upload that isn't one of a folder.
     */
    fun pack(upload: Path, pack: OutputStream, stored: Path?) {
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
        if (stored == null) return PictureFolder.pack(files, pack)
        ZipFile(stored.toFile()).use { zip -> PictureFolder.pack(zip.filesBut(files) + files, pack) }
    }

    private fun ZipFile.filesBut(replaced: List<PictureFolder.PackedFile>): List<PictureFolder.PackedFile> {
        val names = replaced.mapTo(HashSet()) { it.name }
        return entries().asSequence().filterNot { it.name in names }
            .map { PictureFolder.PackedFile(it.name) { getInputStream(it) } }
            .toList()
    }

    private fun Path.read(from: Long, size: Int): ByteArray = inputStream().use { input ->
        input.skipNBytes(from)
        input.readNBytes(size)
    }

    private const val MAX_LIST_BYTES = 16 * 1024 * 1024
}
