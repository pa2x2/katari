package app.katari.desktop.storage

import app.katari.core.common.platform.LinuxApi
import java.io.IOException
import java.nio.file.FileStore
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/** Linux: udev links each labelled device as /dev/disk/by-label/<label>, escaping characters such as spaces as \xNN. */
@LinuxApi
internal object UdevDiskLabels : DiskLabels {
    private val escape = Regex("""\\x([0-9a-fA-F]{2})""")

    override fun labelOf(store: FileStore): String? {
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
        }?.name?.let(::unescaped)
    }

    private fun unescaped(name: String): String = escape.replace(name) {
        it.groupValues[1].toInt(16).toChar().toString()
    }
}
