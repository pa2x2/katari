package eu.kanade.presentation.more.settings.screen.data

import app.katari.core.common.platform.PlatformFacility
import java.io.File

/** The storage the app keeps its files on, which the data settings show the free space of. */
@PlatformFacility
interface StorageVolumes {
    /** Each storage, in the order the settings list them. Reads the disks, so call it off the main thread. */
    fun volumes(): List<StorageVolume>

    /** The free and total space of the storage [root] is on. Reads the disk, so call it off the main thread. */
    fun space(root: File): StorageSpace
}

/**
 * A storage the data settings list: a folder on it, and the name people know it by, such as the system's name for
 * the shared storage or an SD card, or a disk's label.
 */
data class StorageVolume(val root: File, val name: String)

data class StorageSpace(val availableBytes: Long, val totalBytes: Long)
