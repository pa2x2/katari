package app.katari.localtitle.chapter

/** A [file] that is a chapter by its name, with what the names say of it. */
class FoundChapter<out F>(
    val file: F,
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val name: String,
    /** As [eu.kanade.tachiyomi.source.entry.SEntryChapter.number] takes it. */
    val number: String?,
    val group: String?,
)
