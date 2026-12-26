package app.katari.localtitle.chapter

import eu.kanade.tachiyomi.source.entry.EntryType

/** Tells a book chapter's address from a comic's, which is only its title's folder and its file. */
private const val BOOK_PREFIX = "localbooks/"

/** Where a chapter lies: at [path] in the folder [titleFolder] of the titles of its type, with `/` between folders. */
class ChapterPlace(val titleFolder: String, val path: String)

/** The address the local source gives the chapter at [path] in the folder [titleFolder] of the titles of [type]. */
fun chapterAddress(type: EntryType, titleFolder: String, path: String): String = when (type) {
    EntryType.BOOK -> "$BOOK_PREFIX$titleFolder/$path"
    EntryType.MANGA, EntryType.ANIME -> "$titleFolder/$path"
}

/** Where the chapter of a title of [type] with this [address] lies; null for an address no such title gives. */
fun chapterPlace(type: EntryType, address: String): ChapterPlace? {
    val place = if (type == EntryType.BOOK) {
        address.removePrefix(BOOK_PREFIX).takeIf { it != address } ?: return null
    } else {
        address
    }
    return if ('/' in place) ChapterPlace(place.substringBefore('/'), place.substringAfter('/')) else null
}
