package tachiyomi.domain.entry.service

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.service.LibraryPreferences

private const val DECLARED_CHAPTER_ORDER = "katari.declared_chapter_order"

/**
 * Whether someone put the entry's chapters in order by hand, as the local source's `details.json` can. Such an entry
 * starts out sorted by source, since the default sort by number would move the chapters without one to the end.
 */
val Entry.hasDeclaredChapterOrder: Boolean
    get() = DECLARED_CHAPTER_ORDER in memo

/** [this] source memo, marked with whether the chapters come in a declared order. */
fun JsonObject.withDeclaredChapterOrder(declared: Boolean): JsonObject =
    JsonObject(if (declared) this + (DECLARED_CHAPTER_ORDER to JsonPrimitive(true)) else this - DECLARED_CHAPTER_ORDER)

/** The chapter flags [entry] gets when it joins the library or is reset to the saved defaults. */
fun LibraryPreferences.defaultChapterFlags(entry: Entry): Long {
    val flags = defaultChapterFlags()
    if (!entry.hasDeclaredChapterOrder) return flags
    return flags and Entry.CHAPTER_SORTING_MASK.inv() or Entry.CHAPTER_SORTING_SOURCE
}
