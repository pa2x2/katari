package app.katari.extension.compat.media

import java.io.IOException
import java.nio.ByteBuffer

/** The size of an MP4 file's first video track, as its sample description (ISO/IEC 14496-12) gives it. */
class Mp4VideoSize private constructor(val width: Int, val height: Int) {

    /** A box's content, from [start] to [end], after its header. */
    private class Box(val type: String, val start: Long, val end: Long)

    companion object {
        private const val HEADER_BYTES = 8
        private const val LONG_SIZE_BYTES = 8

        // The sizes a header gives for a box that runs on to the end, and for one whose size follows as a long
        private const val SIZE_TO_THE_END = 0L
        private const val SIZE_FOLLOWS = 1L

        // How far a box's fields lie into its content
        private const val HANDLER_TYPE = 8
        private const val FIRST_SAMPLE_ENTRY = 8
        private const val ENTRY_WIDTH = HEADER_BYTES + 24

        /** Null for a file without a video track. */
        @Throws(IOException::class)
        fun read(file: HttpFile): Mp4VideoSize? {
            val first = file.boxAt(0, Long.MAX_VALUE)
            if (first.type != "ftyp") throw IOException("not an MP4 file")
            val movie = file.boxes(first.end, Long.MAX_VALUE).firstOrNull { it.type == "moov" } ?: return null
            return file.boxes(movie.start, movie.end)
                .filter { it.type == "trak" }
                .mapNotNull { file.child(it, "mdia") }
                .firstOrNull { file.isVideo(it) }
                ?.let { file.videoSize(it) }
        }

        private fun HttpFile.isVideo(media: Box): Boolean {
            val handler = child(media, "hdlr") ?: return false
            return String(read(handler.start + HANDLER_TYPE, 4), Charsets.ISO_8859_1) == "vide"
        }

        private fun HttpFile.videoSize(media: Box): Mp4VideoSize? {
            val descriptions = child(media, "minf")?.let { child(it, "stbl") }?.let { child(it, "stsd") } ?: return null
            val size = ByteBuffer.wrap(read(descriptions.start + FIRST_SAMPLE_ENTRY + ENTRY_WIDTH, 4))
            return Mp4VideoSize(size.short.toUShort().toInt(), size.short.toUShort().toInt())
        }

        private fun HttpFile.child(parent: Box, type: String): Box? =
            boxes(parent.start, parent.end).firstOrNull { it.type == type }

        private fun HttpFile.boxes(start: Long, end: Long): Sequence<Box> = sequence {
            var next = start
            while (next < end) {
                val box = boxAt(next, end)
                yield(box)
                next = box.end
            }
        }

        /** The box at [offset], which ends by [limit]. */
        private fun HttpFile.boxAt(offset: Long, limit: Long): Box {
            val header = ByteBuffer.wrap(read(offset, HEADER_BYTES))
            val shortSize = header.int.toUInt().toLong()
            val type = String(header.array(), 4, 4, Charsets.ISO_8859_1)
            val contentStart = offset + HEADER_BYTES + if (shortSize == SIZE_FOLLOWS) LONG_SIZE_BYTES else 0
            val end = when (shortSize) {
                SIZE_TO_THE_END -> limit
                SIZE_FOLLOWS -> offset + ByteBuffer.wrap(read(offset + HEADER_BYTES, LONG_SIZE_BYTES)).long
                else -> offset + shortSize
            }
            if (end < contentStart || end > limit) throw IOException("damaged MP4 box $type at $offset")
            return Box(type, contentStart, end)
        }
    }
}
