package eu.kanade.tachiyomi.data.cache

import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.Inject
import okio.FileSystem
import okio.Path
import okio.SYSTEM

/**
 * Downloaded covers among the files the system or the user may clear, since they can be downloaded again, and the covers
 * users set among those the app keeps, since nothing could bring them back.
 */
@Inject
class PrivateCoverCacheDirectories(private val directories: AppPrivateDirectories) : CoverCacheDirectories {
    override val covers: Path
        get() = existing(directories.cache / "covers")
    override val customCovers: Path
        get() = existing(directories.files / "covers" / "custom")

    private fun existing(directory: Path): Path = directory.also(FileSystem.SYSTEM::createDirectories)
}
