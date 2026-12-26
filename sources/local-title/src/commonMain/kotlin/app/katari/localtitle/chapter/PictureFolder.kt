package app.katari.localtitle.chapter

import app.katari.localtitle.file.isSystemFile
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

/**
 * Packs a chapter that is a folder of pictures into one file and back, so it travels as one instead of as a file for
 * every page. The same files always make the same bytes, on every device: the pack is named by its content, and one
 * device made different from another's would pass for another chapter.
 *
 * It is a zip that stores its files as they are, since pictures hardly get smaller.
 */
object PictureFolder {
    class PackedFile(val name: String, val open: () -> InputStream)

    fun pack(files: List<PackedFile>, output: OutputStream) {
        val packed = files.filterNot { isSystemFile(it.name) }.sortedBy { it.name }
        require(packed.size <= MAX_FILES) { "Too many files in a chapter's folder: ${packed.size}" }
        val zip = ZipWriter(output)
        packed.forEach { file -> zip.add(file.name, file.open().use(InputStream::readBytes)) }
        zip.finish()
    }

    /** Hands each file in [pack] to [put] with its name, one after the other. */
    fun unpack(pack: InputStream, put: (name: String, content: InputStream) -> Unit) {
        ZipInputStream(pack).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                require('/' !in entry.name && '\\' !in entry.name && entry.name != "..") {
                    "Not a file of a chapter's folder: ${entry.name}"
                }
                put(entry.name, zip)
            }
        }
    }

    private const val MAX_FILES = 0xFFFF
}

/** Writes only what [PictureFolder] needs of a zip, as the platforms' own writers differ in the bytes they make. */
private class ZipWriter(private val output: OutputStream) {
    private class Written(val name: ByteArray, val crc: Long, val size: Int, val offset: Long)

    private val files = ArrayList<Written>()
    private var position = 0L

    fun add(name: String, content: ByteArray) {
        val file = Written(name.encodeToByteArray(), CRC32().apply { update(content) }.value, content.size, position)
        int(LOCAL_FILE)
        describe(file)
        bytes(file.name)
        bytes(content)
        files += file
        // A larger one needs a longer form of the format
        require(position <= MAX_BYTES) { "A chapter's folder is larger than 4 GB" }
    }

    fun finish() {
        val start = position
        files.forEach { file ->
            int(DIRECTORY_FILE)
            short(VERSION)
            describe(file)
            // Comment, disk and attributes
            short(0)
            short(0)
            short(0)
            int(0)
            int(file.offset)
            bytes(file.name)
        }
        val size = position - start
        int(DIRECTORY_END)
        short(0)
        short(0)
        short(files.size)
        short(files.size)
        int(size)
        int(start)
        short(0)
        output.flush()
    }

    private fun describe(file: Written) {
        short(VERSION)
        short(NAMES_IN_UTF8)
        // Stored as it is, at the first time a zip can hold
        short(0)
        short(0)
        short(FIRST_DATE)
        int(file.crc)
        int(file.size.toLong())
        int(file.size.toLong())
        short(file.name.size)
        short(0)
    }

    private fun short(value: Int) = bytes(byteArrayOf(value.toByte(), (value shr 8).toByte()))

    private fun int(value: Long) = bytes(ByteArray(4) { (value shr (8 * it)).toByte() })

    private fun bytes(bytes: ByteArray) {
        output.write(bytes)
        position += bytes.size
    }

    private companion object {
        const val LOCAL_FILE = 0x04034B50L
        const val DIRECTORY_FILE = 0x02014B50L
        const val DIRECTORY_END = 0x06054B50L
        const val VERSION = 20
        const val NAMES_IN_UTF8 = 1 shl 11

        /** January 1, 1980. */
        const val FIRST_DATE = 0x21
        const val MAX_BYTES = 0xFFFFFFFFL
    }
}
