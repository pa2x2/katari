package app.katari.desktop.storage

import java.io.IOException
import java.nio.file.FileStore
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/**
 * The name file managers show for the disk [path] is on: its filesystem label, or else the folder it is mounted at,
 * such as `/home`.
 */
internal fun diskName(path: Path): String {
    val store = Files.getFileStore(path)
    return label(store) ?: mountPoint(path, store).toString()
}

// udev links each labelled device as /dev/disk/by-label/<label>, escaping characters such as spaces as \xNN.
private fun label(store: FileStore): String? {
    val device = try {
        Path.of(store.name()).toRealPath()
    } catch (_: IOException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    val links = try {
        Path.of("/dev/disk/by-label").listDirectoryEntries()
    } catch (_: IOException) {
        return null
    }
    return links.firstOrNull { link ->
        try {
            link.toRealPath() == device
        } catch (_: IOException) {
            false
        }
    }?.name?.let(::unescapeUdev)
}

private fun unescapeUdev(name: String): String =
    UDEV_ESCAPE.replace(name) { it.groupValues[1].toInt(16).toChar().toString() }

private fun mountPoint(path: Path, store: FileStore): Path {
    var mount = path.toAbsolutePath()
    while (true) {
        val parent = mount.parent ?: return mount
        if (Files.getFileStore(parent) != store) return mount
        mount = parent
    }
}

private val UDEV_ESCAPE = Regex("""\\x([0-9a-fA-F]{2})""")
