package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Packs each model that builds before packages kept as a folder (`<root>/<key>/`: [UpscalerFiles] and [ABOUT]) into
 * its package, [place]d under the folder's name, and removes the folders, the work folders of adds those builds left
 * unfinished among them.
 */
internal fun repackFolders(root: File, scratch: () -> File, place: (model: String, built: File) -> Unit) {
    root.listFiles(File::isDirectory).orEmpty().forEach { folder ->
        val about = folder.read(ABOUT, UserUpscalerDescription.serializer())
        val format = folder.read(UpscalerFiles.FORMAT, UpscalerFormat.serializer())
        val graph = File(folder, UpscalerFiles.GRAPH)
        val weights = File(folder, UpscalerFiles.WEIGHTS)
        if (about != null && format != null && graph.isFile && weights.isFile) {
            val work = scratch()
            try {
                val built = File(work, folder.name)
                UserUpscalerPackage.write(built, about, format, graph, weights)
                place(folder.name, built)
            } finally {
                work.deleteRecursively()
            }
        }
        folder.deleteRecursively()
    }
}

private fun <T> File.read(name: String, serializer: KSerializer<T>): T? =
    runCatching { json.decodeFromString(serializer, File(this, name).readText()) }.getOrNull()

private const val ABOUT = "about.json"
private val json = Json { ignoreUnknownKeys = true }
