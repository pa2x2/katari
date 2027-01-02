package app.katari.model.image

/**
 * Pixels decoded for models. Desktop engines read plain pixels, so hosts convert what their decoder produces
 * once, as they decode a region.
 */
actual class ModelBitmap internal constructor(
    internal val pixels: ArgbPixels,
)

actual fun ArgbPixels.toModelBitmap(): ModelBitmap = ModelBitmap(this)

/** Nothing to free early: the pixels live on the heap. */
actual fun ModelBitmap.release() = Unit

actual fun ModelBitmap.readPixels(): ArgbPixels =
    ArgbPixels(pixels.width, pixels.height, pixels.values.copyOf())
