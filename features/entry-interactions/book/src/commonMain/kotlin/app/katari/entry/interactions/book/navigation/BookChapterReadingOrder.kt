package app.katari.entry.interactions.book.navigation

import app.katari.entry.interactions.viewer.EntryChildWindow
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.ReadableChapter

/**
 * Stable reading order for one BOOK entry, with constant-time chapter positioning. It holds the chapters reading
 * reaches; the ones locked at their source between them are kept beside them, so a chapter's end can say it skips them.
 *
 * The document reader observes locations on the main thread, so finding an adjacent chapter or
 * activating a chapter must not repeatedly walk a large catalogue.
 */
internal class BookChapterReadingOrder(
    readable: List<ReadableChapter>,
    /** Whether the entry's chapters are in several languages, so each says which it is in. */
    val showsLanguages: Boolean,
) {
    val chapters = readable.map(ReadableChapter::chapter)

    private val lockedAfterByChapterId = readable.filter { it.lockedAfter.isNotEmpty() }
        .associate { it.chapter.id to it.lockedAfter }

    /** The chapters locked at their source between [chapterId] and the next one reading reaches. */
    fun lockedAfter(chapterId: Long): List<EntryChapter> = lockedAfterByChapterId[chapterId].orEmpty()

    private val indicesByChapterId = buildMap(chapters.size) {
        chapters.forEachIndexed { index, chapter ->
            check(put(chapter.id, index) == null) { "BOOK reading order contains duplicate chapter ${chapter.id}" }
        }
    }

    fun indexOf(chapterId: Long): Int = indicesByChapterId[chapterId] ?: -1

    fun window(chapterId: Long): EntryChildWindow<EntryChapter>? {
        val index = indexOf(chapterId)
        if (index !in chapters.indices) return null
        return EntryChildWindow(
            current = chapters[index],
            previous = chapters.getOrNull(index - 1),
            next = chapters.getOrNull(index + 1),
        )
    }
}
