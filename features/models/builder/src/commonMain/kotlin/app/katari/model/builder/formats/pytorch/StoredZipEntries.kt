package app.katari.model.builder.formats.pytorch

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.storage.bytesAt
import java.nio.ByteBuffer

internal class StoredZipEntry(val offset: Int, val size: Int)

/**
 * The uncompressed entries of a mapped zip, read from its central directory. Local headers may
 * leave sizes to a trailing data descriptor (PyTorch's writer does), so only their name and padding lengths are read.
 */
internal fun ByteBuffer.storedZipEntries(): Map<String, StoredZipEntry> {
    val end = findEndOfCentralDirectory()
    val count = getShort(end + 10).toInt() and 0xFFFF
    var position = getInt(end + 16)
    if (position == -1 || count == 0xFFFF) throw UnsupportedModelException("zip64 archives are not read")
    val entries = mutableMapOf<String, StoredZipEntry>()
    repeat(count) {
        if (getInt(position) != CENTRAL_ENTRY) throw UnsupportedModelException("broken zip central directory")
        val method = getShort(position + 10).toInt()
        val size = getInt(position + 24)
        val nameLength = getShort(position + 28).toInt() and 0xFFFF
        val extraLength = getShort(position + 30).toInt() and 0xFFFF
        val commentLength = getShort(position + 32).toInt() and 0xFFFF
        val header = getInt(position + 42)
        val name = bytesAt(position + 46, nameLength).decodeToString()
        if (method == STORED) entries[name] = StoredZipEntry(header + localHeaderLength(header), size)
        position += 46 + nameLength + extraLength + commentLength
    }
    return entries
}

private const val END_OF_CENTRAL_DIRECTORY = 0x06054b50
private const val CENTRAL_ENTRY = 0x02014b50
private const val LOCAL_ENTRY = 0x04034b50
private const val STORED = 0
private const val LONGEST_ZIP_COMMENT = 0xFFFF

private fun ByteBuffer.findEndOfCentralDirectory(): Int {
    val last = limit() - 22
    for (position in last downTo maxOf(0, last - LONGEST_ZIP_COMMENT)) {
        if (getInt(position) == END_OF_CENTRAL_DIRECTORY) return position
    }
    throw UnsupportedModelException("not a zip archive")
}

private fun ByteBuffer.localHeaderLength(header: Int): Int {
    if (getInt(header) != LOCAL_ENTRY) throw UnsupportedModelException("broken zip entry header")
    return 30 + (getShort(header + 26).toInt() and 0xFFFF) + (getShort(header + 28).toInt() and 0xFFFF)
}
