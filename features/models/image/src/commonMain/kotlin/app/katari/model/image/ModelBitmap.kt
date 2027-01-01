package app.katari.model.image

/** Decoded pixels of an image region, in the platform's own bitmap type, which its engines read. */
expect class ModelBitmap

expect fun ArgbPixels.toModelBitmap(): ModelBitmap

/** Frees the pixels at once rather than when the bitmap is collected; the bitmap is not used afterwards. */
expect fun ModelBitmap.release()

/** The bitmap's pixels, which the caller owns. */
expect fun ModelBitmap.readPixels(): ArgbPixels
