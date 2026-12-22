package tachiyomi.domain.entry.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

class ChapterLanguageOrderTest {

    @Test
    fun `a title in several languages is read in one, and goes back to it after a chapter only another one has`() {
        val entry = Entry.create().copy(id = 1L, chapterFlags = Entry.CHAPTER_SORTING_NUMBER)
        val english = listOf(chapter(1, "en", 1.0), chapter(2, "en", 2.0), chapter(4, "en", 4.0))
        val french = listOf(
            chapter(11, "fr", 1.0),
            chapter(12, "fr", 2.0),
            chapter(13, "fr", 3.0),
            chapter(14, "fr", 4.0),
        )
        val chapters = english + french
        fun viewing(open: EntryChapter, vararg opened: Long) = chapters
            .sortedForReading(
                entry,
                MergedReading.viewing(MergeKind.PARTS, entry, chapters, progress(opened.toList()), open),
            )
            .map(EntryChapter::id)

        viewing(english[1]) shouldBe listOf(1L, 2L, 13L, 4L)
        viewing(french[1]) shouldBe listOf(11L, 12L, 13L, 14L)
        // French's 3 was opened while reading English, by Continue or from the list, which doesn't switch to French
        viewing(french[2], 1L, 2L) shouldBe listOf(1L, 2L, 13L, 4L)

        // A chapter read in English isn't offered again in French
        val readTo = chapters.map { it.copy(read = it.id in setOf(1L, 2L, 13L)) }
        val reading = MergedReading.fromProgress(MergeKind.PARTS, entry, readTo, progress(listOf(1L, 2L, 13L)))
        readTo.firstToContinue(entry, reading)?.id shouldBe 4L
    }

    private fun progress(opened: List<Long>) = opened.mapIndexed { index, id ->
        EntryProgressState(
            entryId = 1L,
            chapterId = id,
            resourceKey = "chapter:$id",
            locator = EntryProgressLocator(kind = "page", position = 1),
            locatorUpdatedAt = index + 1L,
            completionUpdatedAt = 0L,
        )
    }

    private fun chapter(id: Long, language: String, number: Double) = EntryChapter.create().copy(
        id = id,
        entryId = 1L,
        url = "/$id",
        name = "Chapter $number",
        chapterNumber = number,
        language = language,
    )
}
