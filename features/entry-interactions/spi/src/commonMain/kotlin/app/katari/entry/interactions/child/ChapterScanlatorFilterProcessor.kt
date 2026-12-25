package app.katari.entry.interactions.child

import app.katari.entry.interactions.runtime.EntryScanlatorFilterProcessor
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Filters children by the scanlators their source credits, which every entry type keeps the same way. */
object ChapterScanlatorFilterProcessor : EntryScanlatorFilterProcessor {

    override fun scanlatorsFor(entry: Entry, chapter: EntryChapter): List<String> =
        chapter.scanlators.mapNotNull { normalizeScanlator(entry, it) }

    override fun normalizeScanlator(entry: Entry, scanlator: String): String? =
        scanlator.trim().takeIf(String::isNotEmpty)
}
