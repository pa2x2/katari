package eu.kanade.tachiyomi.data.coil

import app.katari.core.common.platform.PlatformFacility
import coil3.ImageLoader
import coil3.PlatformContext

/** What the app's image loader ([AppImageLoaderBindings]) takes from the platform it runs on. */
@PlatformFacility
interface ImageLoaderPlatform {
    val context: PlatformContext

    /** How much slower than normal the system plays animations, 0 when it turns them off. */
    val animatorDurationScale: Float

    /** What only the platform sets, such as Android's smaller bitmaps on a low-memory device or a disk cache folder. */
    fun configure(builder: ImageLoader.Builder)
}
