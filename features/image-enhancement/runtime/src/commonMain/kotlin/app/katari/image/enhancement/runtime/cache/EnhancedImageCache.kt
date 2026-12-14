package app.katari.image.enhancement.runtime.cache

import app.katari.image.enhancement.api.result.EnhancedImage
import app.katari.image.enhancement.api.result.EnhancedImageBand
import app.katari.model.image.ImageContentKey
import app.katari.model.image.ImageSize
import com.jakewharton.disklrucache.DiskLruCache
import eu.kanade.tachiyomi.util.lang.Hash
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Persistent, size-limited store of enhanced images, evicting the least recently used first. Each entry holds a
 * manifest and the bands' PNGs one after another, which bands read in place. Unreadable entries are treated as absent.
 */
internal class EnhancedImageCache(
    directory: () -> File,
    private val maximumBytes: Long,
) {
    private val cache by lazy { DiskLruCache.open(directory(), CACHE_VERSION, VALUE_COUNT, maximumBytes) }
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun read(key: EnhancementCacheKey, original: ImageContentKey): EnhancedImage? {
        val manifest = try {
            cache.get(key.digest)?.use { it.getString(MANIFEST) }
        } catch (_: IOException) {
            null
        } ?: return null
        val stored = try {
            json.decodeFromString(StoredEnhancement.serializer(), manifest)
        } catch (_: SerializationException) {
            cache.remove(key.digest)
            return null
        }
        return try {
            EnhancedImage(
                original = original,
                size = ImageSize(stored.width, stored.height),
                scale = stored.scale,
                bands = stored.bands.map { band ->
                    EnhancedImageBand(band.top, band.height) { openBand(key, band) }
                },
            )
        } catch (_: IllegalArgumentException) {
            cache.remove(key.digest)
            null
        }
    }

    /** Stores [bands], each an encoded PNG of the rows its [StoredBand] names; false when it could not be stored. */
    @Synchronized
    fun write(
        key: EnhancementCacheKey,
        width: Int,
        height: Int,
        scale: Int,
        bands: List<Pair<IntRange, ByteArray>>,
    ): Boolean {
        var offset = 0L
        val stored = StoredEnhancement(
            width = width,
            height = height,
            scale = scale,
            bands = bands.map { (rows, png) ->
                StoredBand(rows.first, rows.last - rows.first + 1, offset, png.size.toLong()).also {
                    offset += png.size
                }
            },
        )
        var editor: DiskLruCache.Editor? = null
        return try {
            editor = cache.edit(key.digest) ?: return false
            editor.set(MANIFEST, json.encodeToString(StoredEnhancement.serializer(), stored))
            editor.newOutputStream(PIXELS).use { output -> bands.forEach { (_, png) -> output.write(png) } }
            editor.commit()
            true
        } catch (_: IOException) {
            editor?.abortUnlessCommitted()
            false
        }
    }

    private fun openBand(key: EnhancementCacheKey, band: StoredBand): InputStream {
        val snapshot = synchronized(this) { cache.get(key.digest) } ?: throw IOException("Enhanced image was removed")
        return BandInputStream(snapshot, band.offset, band.length)
    }

    private class BandInputStream(
        private val snapshot: DiskLruCache.Snapshot,
        offset: Long,
        private var remaining: Long,
    ) : InputStream() {
        private val pixels = snapshot.getInputStream(PIXELS)

        init {
            var skipped = 0L
            while (skipped < offset) {
                val step = pixels.skip(offset - skipped)
                if (step <= 0) throw IOException("Enhanced image ends before its band")
                skipped += step
            }
        }

        override fun read(): Int {
            if (remaining <= 0) return -1
            return pixels.read().also { if (it >= 0) remaining-- }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0) return -1
            val read = pixels.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
            if (read > 0) remaining -= read
            return read
        }

        override fun close() = snapshot.close()
    }

    private companion object {
        /** Bump when the stored representation changes incompatibly. */
        const val CACHE_VERSION = 1
        const val VALUE_COUNT = 2
        const val MANIFEST = 0
        const val PIXELS = 1
    }
}

/** Identity of one enhancement run. Any change to the image, the steps, or the models produces a new key. */
internal data class EnhancementCacheKey(
    val parts: List<String>,
) {
    val digest: String by lazy { Hash.sha256(parts.joinToString("\u0000")) }
}
