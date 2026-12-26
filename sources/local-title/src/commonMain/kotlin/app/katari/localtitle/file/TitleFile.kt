package app.katari.localtitle.file

/** A file or folder in a title's folder, wherever its bytes are. [F] is the type itself. */
interface TitleFile<out F : TitleFile<F>> {
    val name: String
    val isFolder: Boolean

    /** What a folder holds, in any order. */
    fun files(): List<F>

    /** Whether a folder has a picture straight in it. */
    fun holdsPictures(): Boolean
}
