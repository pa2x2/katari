package tachiyomi.domain.entry.model

/**
 * [chapter]'s name for a line under this entry's title; null when the source says the title is always one chapter, as
 * the title already names it.
 */
fun Entry.nameOf(chapter: EntryChapter): String? = chapter.name.takeUnless { singleChapter }
