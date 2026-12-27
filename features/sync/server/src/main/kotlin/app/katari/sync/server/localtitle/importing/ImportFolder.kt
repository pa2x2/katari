package app.katari.sync.server.localtitle.importing

import app.katari.localtitle.file.isHiddenFile
import app.katari.localtitle.file.isSystemFile
import app.katari.localtitle.file.titlesFolder
import app.katari.sync.records.file.isPlainFileName
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import java.nio.file.FileSystemLoopException
import java.nio.file.FileVisitResult
import java.nio.file.Path
import java.text.Normalizer
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.visitFileTree

/**
 * The folder on the server's machine that titles are imported from. Each folder in it is a title, and in those named
 * as an app's storage location names them ([titlesFolder]), each folder is a title of that type.
 */
class ImportFolder(val path: Path) {
    val isThere: Boolean get() = path.isDirectory()

    /** By name. Throws an [java.io.IOException] when the folder can't be read. */
    internal fun titles(): List<ImportableFolder> = path.folders()
        .flatMap { folder ->
            val type = EntryType.entries.find { it.titlesFolder == folder.name }
            when (type) {
                null -> listOf(ImportableFolder(folder.name, type = null, folder))
                else -> folder.folders().map { ImportableFolder("${folder.name}/${it.name}", type, it) }
            }
        }
        .sortedWith { a, b -> a.name.compareToCaseInsensitiveNaturalOrder(b.name) }

    private fun Path.folders(): List<Path> =
        listDirectoryEntries().filter { it.isDirectory() && !isHiddenFile(it.name) && !isSystemFile(it.name) }
}

/** The folder of a title. */
internal class ImportableFolder(
    /** Where it lies in the [ImportFolder], with `/` between folders. */
    val place: String,
    /** Null where only its files tell. */
    val type: EntryType?,
    private val folder: Path,
) {
    val name: String = folder.name.normalized()

    /**
     * Everything that is in it, as a device sends what is in a title's folder: hidden folders too, which hold pictures
     * that aren't chapters.
     */
    fun files(): List<FolderFile> {
        val files = ArrayList<FolderFile>()
        folder.visitFileTree(followLinks = true) {
            onPreVisitDirectory { directory, _ ->
                if (directory != folder && isSystemFile(directory.name)) {
                    FileVisitResult.SKIP_SUBTREE
                } else {
                    FileVisitResult.CONTINUE
                }
            }
            onVisitFile { file, attributes ->
                val names = folder.relativize(file).map { it.name }
                if (attributes.isRegularFile &&
                    attributes.size() > 0 &&
                    !isSystemFile(file.name) &&
                    names.all(::isPlainFileName)
                ) {
                    val path = names.joinToString("/").normalized()
                    files += FolderFile(path, file, attributes.size(), attributes.lastModifiedTime().toMillis())
                }
                FileVisitResult.CONTINUE
            }
            onVisitFileFailed { _, problem ->
                // A link back to a folder around it, all of which is read already
                if (problem is FileSystemLoopException) FileVisitResult.CONTINUE else throw problem
            }
        }
        return files
    }

    /** As the names in a `details.json` and those of files sent from a browser are written. */
    private fun String.normalized() = Normalizer.normalize(this, Normalizer.Form.NFC)
}

internal class FolderFile(
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val source: Path,
    val size: Long,
    /** Epoch milliseconds. */
    val modifiedAt: Long,
)
