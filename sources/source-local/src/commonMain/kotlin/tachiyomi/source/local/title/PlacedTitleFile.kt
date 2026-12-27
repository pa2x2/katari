package tachiyomi.source.local.title

import app.katari.localtitle.file.TitleFile
import app.katari.localtitle.file.TitleFileTree
import app.katari.localtitle.file.namesInPath

/**
 * A file or folder of a title, [here] in this device's storage, [there] on the server, or both. Where the two differ,
 * the one here is what the person sees.
 */
internal class PlacedTitleFile(private val here: StoredTitleFile?, private val there: TitleFileTree?) :
    TitleFile<PlacedTitleFile> {

    override val name: String get() = here?.name ?: there?.name.orEmpty()
    override val isFolder: Boolean get() = here?.isFolder ?: (there?.isFolder == true)

    /** Where the server has it in the title's folder, null where it doesn't. */
    val serverPath: String? get() = there?.path

    /** Null where only the server has it. */
    val stored: StoredTitleFile? get() = here

    override fun files(): List<PlacedTitleFile> {
        val stored = here?.files().orEmpty()
        val onServer = there?.files().orEmpty().associateBy { it.name }
        val names = stored.mapTo(HashSet()) { it.name }
        return stored.map { PlacedTitleFile(it, onServer[it.name]) } +
            onServer.values.filterNot { it.name in names }.map { PlacedTitleFile(here = null, it) }
    }

    // The server's side first, as Android's storage would be asked for the files of each chapter of a comic otherwise
    override fun holdsPictures(): Boolean = there?.holdsPictures() == true || here?.holdsPictures() == true

    /**
     * What lies at [path] in this folder, null where nothing does.
     *
     * @throws IllegalArgumentException for a path that could lead out of the folder.
     */
    fun find(path: String): PlacedTitleFile? =
        namesInPath(path).fold<String, PlacedTitleFile?>(this) { folder, name -> folder?.child(name) }

    /** The folder in this one that holds what lies at [path]. */
    fun findFolderOf(path: String): PlacedTitleFile? =
        if ('/' in path) find(path.substringBeforeLast('/')) else this

    private fun child(name: String): PlacedTitleFile? {
        val stored = here?.file?.findFile(name)?.let(StoredTitleFile::of)
        val onServer = there?.find(name)
        return if (stored == null && onServer == null) null else PlacedTitleFile(stored, onServer)
    }
}
