package eu.kanade.presentation.more.settings.screen.data

import android.app.Application
import android.os.storage.StorageManager
import androidx.core.content.getSystemService
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.storage.DiskUtil
import okio.Path
import okio.Path.Companion.toOkioPath

/** The shared storage and any mounted SD card or USB drive, named as the system names them. */
@Inject
class AndroidStorageVolumes(private val application: Application) : StorageVolumes {
    override fun volumes(): List<StorageVolume> {
        val storageManager = application.getSystemService<StorageManager>()
        return DiskUtil.getExternalStorages(application).map { root ->
            val name = storageManager?.getStorageVolume(root)?.getDescription(application)
            StorageVolume(root = root.toOkioPath(), name = name ?: root.absolutePath)
        }
    }

    override fun space(root: Path): StorageSpace = StorageSpace(
        availableBytes = DiskUtil.getAvailableStorageSpace(root.toFile()),
        totalBytes = DiskUtil.getTotalStorageSpace(root.toFile()),
    )
}
