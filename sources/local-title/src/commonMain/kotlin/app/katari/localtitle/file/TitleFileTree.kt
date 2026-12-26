package app.katari.localtitle.file

/** A file of a title known only by its [path] in the title's folder, as where the file itself is elsewhere. */
class TitleFilePath(
    /** With `/` between folders. */
    val path: String,
    /** Whether it is a folder of pictures, a chapter that is kept as one. */
    val isPictureFolder: Boolean,
)

/** A title's folder made of the paths of its files. */
class TitleFileTree private constructor(
    override val name: String,
    /** Where it lies in the title's folder; empty for that folder itself. */
    val path: String,
    private val isPictureFolder: Boolean,
    private val children: Map<String, TitleFileTree>?,
) : TitleFile<TitleFileTree> {
    override val isFolder: Boolean get() = isPictureFolder || children != null

    override fun files(): List<TitleFileTree> = children?.values.orEmpty().toList()

    override fun holdsPictures(): Boolean = isPictureFolder

    /** The file or folder at [path], null where there is none. */
    fun find(path: String): TitleFileTree? =
        path.split('/').fold<String, TitleFileTree?>(this) { folder, name -> folder?.children?.get(name) }

    companion object {
        fun of(files: Collection<TitleFilePath>): TitleFileTree = folder(name = "", path = "", files, depth = 0)

        private fun folder(name: String, path: String, files: Collection<TitleFilePath>, depth: Int): TitleFileTree {
            val children = files.groupBy { it.path.split('/')[depth] }.mapValues { (childName, inChild) ->
                val childPath = if (path.isEmpty()) childName else "$path/$childName"
                val itself = inChild.find { it.path == childPath }
                val inside = inChild.filter { it !== itself }
                when {
                    itself?.isPictureFolder == true || (itself != null && inside.isEmpty()) ->
                        TitleFileTree(childName, childPath, itself.isPictureFolder, children = null)
                    else -> folder(childName, childPath, inside, depth + 1)
                }
            }
            return TitleFileTree(name, path, isPictureFolder = false, children)
        }
    }
}
