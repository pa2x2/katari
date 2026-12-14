package app.katari.model.image

/**
 * A host-owned image that models read region by region.
 *
 * Hosts own decoding because only they know every format they display. Coordinates are source-image pixels.
 */
interface ModelImage {
    /** Stable identity of the encoded image content, used to reuse results computed from it. */
    val key: ImageContentKey
    val size: ImageSize

    /**
     * Decodes [region] subsampled by [sampleSize] (a power of two). The returned bitmap is owned by the caller.
     *
     * Each output pixel must average its block of source pixels, as page decoders do: models lose thin strokes that
     * point sampling skips.
     */
    suspend fun decodeRegion(region: ImageRect, sampleSize: Int): ModelBitmap
}
