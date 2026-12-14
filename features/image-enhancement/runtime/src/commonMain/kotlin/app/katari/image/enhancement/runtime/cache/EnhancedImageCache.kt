package app.katari.image.enhancement.runtime.cache

import app.katari.image.enhancement.api.result.EnhancedImage
import app.katari.image.enhancement.runtime.stored.StoredEnhancedImageFormat
import app.katari.model.image.ImageContentKey
import com.jakewharton.disklrucache.DiskLruCache
import eu.kanade.tachiyomi.util.lang.Hash
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Persistent, size-limited store of enhanced images, evicting the least recently used first. Unreadable entries are
 * treated as absent.
 */
internal class EnhancedImageCache(
    directory: () -> File,
    private val maximumBytes: Long,
) {
    private val cache by lazy { DiskLruCache.open(directory(), CACHE_VERSION, VALUE_COUNT, maximumBytes) }

    fun read(key: EnhancementCacheKey, original: ImageContentKey): EnhancedImage? {
        val image = StoredEnhancedImageFormat.read(original) { open(key) }
        if (image == null) synchronized(this) { cache.remove(key.digest) }
        return image
    }

    /** The entry's file from its start, or null when there is none. */
    fun open(key: EnhancementCacheKey): InputStream? {
        val snapshot = try {
            synchronized(this) { cache.get(key.digest) }
        } catch (_: IOException) {
            null
        } ?: return null
        return object : FilterInputStream(snapshot.getInputStream(VALUE)) {
            override fun close() = snapshot.close()
        }
    }

    /** Stores the file [write] writes; false when it could not be stored. */
    @Synchronized
    fun write(key: EnhancementCacheKey, write: (OutputStream) -> Unit): Boolean {
        var editor: DiskLruCache.Editor? = null
        return try {
            editor = cache.edit(key.digest) ?: return false
            editor.newOutputStream(VALUE).buffered().use(write)
            editor.commit()
            true
        } catch (_: IOException) {
            editor?.abortUnlessCommitted()
            false
        }
    }

    private companion object {
        /** Bump when the stored representation changes incompatibly. */
        const val CACHE_VERSION = 2
        const val VALUE_COUNT = 1
        const val VALUE = 0
    }
}

/** Identity of one enhancement run. Any change to the image, the steps, or the models produces a new key. */
internal data class EnhancementCacheKey(
    val parts: List<String>,
) {
    val digest: String by lazy { Hash.sha256(parts.joinToString("\u0000")) }
}
