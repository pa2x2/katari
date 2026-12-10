package app.katari.desktop.storage

import java.nio.file.FileStore
import java.nio.file.Files
import java.nio.file.Path

/**
 * The name file managers show for the disk [path] is on: its label from [labels], or else the folder it is mounted at,
 * such as `/home`.
 */
internal fun diskName(path: Path, labels: DiskLabels): String {
    val store = Files.getFileStore(path)
    return labels.labelOf(store) ?: mountPoint(path, store).toString()
}

private fun mountPoint(path: Path, store: FileStore): Path {
    var mount = path.toAbsolutePath()
    while (true) {
        val parent = mount.parent ?: return mount
        if (Files.getFileStore(parent) != store) return mount
        mount = parent
    }
}
