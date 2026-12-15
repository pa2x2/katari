package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.user.UserUpscalerFiles
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Keeps each added model as its [UserUpscalerPackage] in `<root>/<key>.upscaler`. A package is written in the scratch
 * folder beside them and moved into place in one step, so a model is never seen half written, and what the app was
 * writing when it closed is gone at the next start.
 */
internal class UserUpscalerPackages(private val root: File) : UserUpscalerFiles {
    private val scratch = File(root, SCRATCH)
    private val watchers = CopyOnWriteArrayList<(model: String) -> Unit>()

    init {
        scratch.deleteRecursively()
        repackFolders(root, scratch = { scratchFolder() }, place = ::place)
    }

    /** A new empty folder on the packages' file system, to write a package in before [place] moves it. */
    fun scratchFolder(): File = Files.createTempDirectory(scratch.apply { mkdirs() }.toPath(), "").toFile()

    /** Moves [built], written in a [scratchFolder], into place as [model]'s package, replacing any. */
    fun place(model: String, built: File) {
        Files.move(
            built.toPath(),
            path(model).toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
        watchers.forEach { it(model) }
    }

    override fun file(model: String): File? = path(model).takeIf(File::isFile)

    override fun put(model: String, source: File) {
        val target = path(model)
        val folder = scratchFolder()
        try {
            val copy = source.copyTo(File(folder, target.name))
            place(model, copy)
        } finally {
            folder.deleteRecursively()
        }
    }

    override fun remove(model: String) {
        if (path(model).delete()) watchers.forEach { it(model) }
    }

    override fun all(): List<String> = root.listFiles().orEmpty()
        .filter { it.isFile && it.name.endsWith(EXTENSION) }
        .map { it.name.removeSuffix(EXTENSION) }

    override fun watch(onChange: (model: String) -> Unit): AutoCloseable {
        watchers += onChange
        return AutoCloseable { watchers -= onChange }
    }

    private fun path(model: String): File = File(root, "$model$EXTENSION").also {
        require(it.parentFile == root) { "$model is not a plain file name" }
    }

    companion object {
        const val EXTENSION = ".upscaler"
        private const val SCRATCH = ".scratch"
    }
}
