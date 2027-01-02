package app.katari.desktop.storage

import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.data.StorageSpace
import eu.kanade.presentation.more.settings.screen.data.StorageVolume
import eu.kanade.presentation.more.settings.screen.data.StorageVolumes
import okio.Path
import okio.Path.Companion.toOkioPath
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.storage.toPath
import tachiyomi.domain.storage.service.StoragePreferences
import java.nio.file.Files

/** The disk holding the app's data, then the one holding the storage location where that is another. */
@Inject
class DesktopStorageVolumes internal constructor(
    private val directories: DesktopDirectories,
    private val diskLabels: DiskLabels,
    private val storagePreferences: StoragePreferences,
    private val storageFiles: StorageFileResolver,
) : StorageVolumes {
    override fun volumes(): List<StorageVolume> {
        val storageLocation = storagePreferences.pickedStorageDirectory()?.let(storageFiles::fromUri)
            ?.takeIf { it.isDirectory }
            ?.toPath()
        return listOfNotNull(directories.data, storageLocation)
            .distinctBy { Files.getFileStore(it) }
            .map { StorageVolume(root = it.toOkioPath(), name = diskName(it, diskLabels)) }
    }

    override fun space(root: Path): StorageSpace {
        val folder = root.toFile()
        return StorageSpace(availableBytes = folder.usableSpace, totalBytes = folder.totalSpace)
    }
}
