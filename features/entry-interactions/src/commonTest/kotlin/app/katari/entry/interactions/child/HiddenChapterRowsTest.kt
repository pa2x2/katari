package app.katari.entry.interactions.child

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergedReading

class HiddenChapterRowsTest {

    @Test
    fun `a chapter hidden in several copies counts once and one still listed in another copy doesn't`() {
        val listed4 = chapter(id = 41, number = 4.0, group = "shown")
        val listed1 = chapter(id = 11, number = 1.0, group = "shown")
        val request = EntryChildListRequest(
            entry = Entry.create().copy(
                id = 1L,
                chapterFlags = Entry.CHAPTER_SORT_DESC or Entry.CHAPTER_SORTING_NUMBER,
            ),
            chapters = listOf(listed4, listed1),
            reading = MergedReading.Parts,
            allChapters = listOf(
                chapter(id = 51, number = 5.0, group = "hidden"),
                chapter(id = 52, number = 5.0, group = "also hidden"),
                listed4,
                chapter(id = 42, number = 4.0, group = "hidden"),
                chapter(id = 31, number = 3.0, group = "hidden"),
                chapter(id = 21, number = 2.0, group = "hidden"),
                listed1,
            ),
        )

        listOf(listed4, listed1).map(EntryChildListRow::Child).withHiddenCounts(request) shouldBe listOf(
            EntryChildListRow.HiddenCount("before-41", count = 1),
            EntryChildListRow.Child(listed4),
            EntryChildListRow.HiddenCount("before-11", count = 2),
            EntryChildListRow.Child(listed1),
        )
    }

    private fun chapter(id: Long, number: Double, group: String): EntryChapter {
        return EntryChapter.create().copy(
            id = id,
            entryId = 1L,
            url = "/chapter/$id",
            chapterNumber = number,
            scanlators = listOf(group),
        )
    }
}
