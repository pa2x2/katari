package app.katari.entry.interactions.anime.addedsubtitle

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.entry.interactions.player.AddedSubtitleFiles
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CopyOnWriteArrayList

/** Added subtitles' files in the app's own files, which only it deletes, each named by its subtitle's id. */
@Inject
@SingleIn(AppScope::class)
internal class PrivateAddedSubtitleFiles(private val directories: AppPrivateDirectories) : AddedSubtitleFiles {
    private val directory by lazy { File(directories.files.toFile(), DIRECTORY).apply { mkdirs() } }
    private val watchers = CopyOnWriteArrayList<(Long) -> Unit>()

    override fun file(id: Long): File? = File(directory, id.toString()).takeIf(File::isFile)

    override fun put(id: Long, source: File) = place(id) { temporary -> source.copyTo(temporary, overwrite = true) }

    fun write(id: Long, content: ByteArray) = place(id) { temporary -> temporary.writeBytes(content) }

    override fun remove(id: Long) {
        if (File(directory, id.toString()).delete()) watchers.forEach { it(id) }
    }

    /** The ids of every subtitle with a file. */
    fun ids(): Set<Long> = directory.list().orEmpty().mapNotNull(String::toLongOrNull).toSet()

    override fun watch(onChange: (id: Long) -> Unit): AutoCloseable {
        watchers += onChange
        return AutoCloseable { watchers -= onChange }
    }

    private inline fun place(id: Long, fill: (File) -> Unit) {
        val temporary = File(directory, "$id.tmp")
        try {
            fill(temporary)
            Files.move(
                temporary.toPath(),
                File(directory, id.toString()).toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            temporary.delete()
        }
        watchers.forEach { it(id) }
    }

    private companion object {
        const val DIRECTORY = "added-subtitles"
    }
}
