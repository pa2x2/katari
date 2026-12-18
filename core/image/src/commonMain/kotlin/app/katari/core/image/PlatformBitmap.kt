package app.katari.core.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect

/**
 * Decoded 8-bit RGBA pixels with premultiplied alpha, in the platform's own bitmap type: what the image decoder writes
 * into and what each platform draws or hands on without a copy.
 */
expect class PlatformBitmap

expect val PlatformBitmap.pixelWidth: Int

expect val PlatformBitmap.pixelHeight: Int

/** The memory the pixels take. */
expect val PlatformBitmap.byteCount: Long

/** The colour of the pixel at [x], [y] as ARGB without premultiplied alpha. */
expect fun PlatformBitmap.argbPixel(x: Int, y: Int): Int

/** Every pixel as ARGB without premultiplied alpha, row by row, in an array the caller owns. */
expect fun PlatformBitmap.argbPixels(): IntArray

/** Frees the pixels at once rather than when the bitmap is collected; the bitmap is not used afterwards. */
expect fun PlatformBitmap.release()

/** Starts uploading the pixels to the GPU, ahead of the frame that first draws them. */
expect fun PlatformBitmap.startUpload()

/** The same pixels as Compose draws them, without a copy; valid until the bitmap is released. */
expect fun PlatformBitmap.asImageBitmap(): ImageBitmap

/** The pixels within [region] as a bitmap of their own that this one can be released without. */
expect fun PlatformBitmap.copyRegion(region: IntRect): PlatformBitmap

/** One bitmap holding [parts] top to bottom, which must share their width; the parts stay the caller's. */
expect fun stackedBitmap(parts: List<PlatformBitmap>): PlatformBitmap
