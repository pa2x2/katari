package app.katari.desktop.storage

import java.nio.file.FileStore

/**
 * The labels the operating system gives disks, which file managers show as their names. Each operating system keeps
 * them its own way, chosen in `StorageBindings`: [UdevDiskLabels] on Linux.
 */
internal fun interface DiskLabels {
    /** The label of the disk behind [store]; null where it has none or the system won't say. */
    fun labelOf(store: FileStore): String?
}
