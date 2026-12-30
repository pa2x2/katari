package eu.kanade.tachiyomi.animesource.model

import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import java.nio.ByteBuffer

/** An `okhttp://` link an extension serves itself, opened by [AnimeHttpSource.createMPVStreamFactory]'s factory. */
interface MPVStreamable {
    /** Puts the next bytes at the start of [buffer] and returns how many: 0 at the end, negative on failure. */
    fun read(buffer: ByteBuffer): Int

    /** The new position, or negative when the stream can't seek. */
    fun seek(position: Long): Long

    /** The size in bytes, or negative when unknown. */
    fun size(): Long

    /** Ends a blocking call; made from another thread. */
    fun cancel()

    fun close()
}
