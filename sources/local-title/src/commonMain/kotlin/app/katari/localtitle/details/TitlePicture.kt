package app.katari.localtitle.details

/** A picture a title shows: the file `details.json` lists, or else the one straight in its folder named for it. */
enum class TitlePicture(private val fileName: String) {
    COVER("cover"),

    /** The wide one behind the title's details. */
    BACKGROUND("background"),
    ;

    /** The path [details] list it at, null where they list none. */
    fun listedIn(details: LocalTitleDetails?): String? = when (this) {
        COVER -> details?.cover
        BACKGROUND -> details?.background
    }?.ifBlank { null }

    /** Whether a picture called [fileName] is named for it, whatever its ending. */
    fun isNamedBy(fileName: String): Boolean =
        fileName.substringBeforeLast('.').equals(this.fileName, ignoreCase = true)
}
