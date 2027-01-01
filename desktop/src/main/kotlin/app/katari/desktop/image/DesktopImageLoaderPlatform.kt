package app.katari.desktop.image

import app.katari.desktop.storage.DesktopDirectories
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.coil.ImageLoaderPlatform
import okio.Path.Companion.toOkioPath

/**
 * One image loader context for the whole application, and the disk cache in the app's cache directory. Desktops have no
 * system animation speed, so images fade in at the normal one.
 */
@Inject
class DesktopImageLoaderPlatform(private val directories: DesktopDirectories) : ImageLoaderPlatform {
    override val context: PlatformContext = PlatformContext.INSTANCE

    override val animatorDurationScale: Float = 1f

    override fun configure(builder: ImageLoader.Builder) {
        builder.diskCache {
            DiskCache.Builder()
                .directory(directories.cache.resolve("image_cache").toOkioPath())
                .build()
        }
    }
}
