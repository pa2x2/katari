package app.katari.image.enhancement.runtime.stored

import app.katari.image.enhancement.api.result.EnhancedImage
import app.katari.image.enhancement.api.result.EnhancedImageBand
import app.katari.model.image.ImageContentKey
import app.katari.model.image.ImageSize
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * The one file an enhanced image is kept in, in the shared cache and beside a download alike: the manifest's length,
 * the manifest, then the bands' encoded images one after another, which bands read in place.
 */
internal object StoredEnhancedImageFormat {
    private val json = Json { ignoreUnknownKeys = true }

    /** Writes [bands], each an encoded image of the rows it names. */
    fun write(output: OutputStream, width: Int, height: Int, scale: Int, bands: List<Pair<IntRange, ByteArray>>) {
        var offset = 0L
        val manifest = StoredEnhancement(
            width = width,
            height = height,
            scale = scale,
            bands = bands.map { (rows, encoded) ->
                StoredBand(rows.first, rows.last - rows.first + 1, offset, encoded.size.toLong()).also {
                    offset += encoded.size
                }
            },
        )
        val encoded = json.encodeToString(StoredEnhancement.serializer(), manifest).encodeToByteArray()
        val data = DataOutputStream(output)
        data.writeInt(encoded.size)
        data.write(encoded)
        bands.forEach { (_, encoded) -> data.write(encoded) }
        data.flush()
    }

    /**
     * The image kept in the file [open] opens from its start, or null when there is none or it can't be read. Each
     * band opens the file again when it is read.
     */
    fun read(original: ImageContentKey, open: () -> InputStream?): EnhancedImage? {
        val (stored, pixelsStart) = try {
            open()?.use(::readManifest)
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } ?: return null
        return try {
            EnhancedImage(
                original = original,
                size = ImageSize(stored.width, stored.height),
                scale = stored.scale,
                bands = stored.bands.map { band ->
                    EnhancedImageBand(band.top, band.height) {
                        val input = open() ?: throw IOException("Enhanced image was removed")
                        BandInputStream(input, pixelsStart + band.offset, band.length)
                    }
                },
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun readManifest(input: InputStream): Pair<StoredEnhancement, Long> {
        val data = DataInputStream(input)
        val length = data.readInt()
        if (length <= 0) throw IOException("Enhanced image has no manifest")
        val manifest = ByteArray(length).also(data::readFully).decodeToString()
        return json.decodeFromString(StoredEnhancement.serializer(), manifest) to Int.SIZE_BYTES + length.toLong()
    }

    /** [length] bytes of [input] from [offset]; closing it closes [input]. */
    private class BandInputStream(
        input: InputStream,
        offset: Long,
        private var remaining: Long,
    ) : FilterInputStream(input) {
        init {
            try {
                var skipped = 0L
                while (skipped < offset) {
                    val step = input.skip(offset - skipped)
                    if (step <= 0) throw IOException("Enhanced image ends before its band")
                    skipped += step
                }
            } catch (error: IOException) {
                input.close()
                throw error
            }
        }

        override fun read(): Int {
            if (remaining <= 0) return -1
            return super.read().also { if (it >= 0) remaining-- }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0) return -1
            val read = super.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
            if (read > 0) remaining -= read
            return read
        }

        override fun skip(count: Long): Long = super.skip(minOf(count, remaining)).also { remaining -= it }

        override fun available(): Int = minOf(super.available().toLong(), remaining).toInt()

        override fun markSupported(): Boolean = false
    }
}
