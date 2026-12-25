package tachiyomi.domain.entry.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

class ChapterGroupOrderTest {

    @Test
    fun `volumes whose numbering restarts are read one after another with the side story published between them`() {
        val entry = Entry.create().copy(
            id = 1L,
            chapterFlags = Entry.CHAPTER_SORT_DESC or Entry.CHAPTER_SORTING_NUMBER,
        )
        // Listed newest first, as sources do
        val chapters = listOf(
            chapter(id = 22, number = 2.0, sourceOrder = 0, group = "v2" to 1),
            chapter(id = 21, number = 1.0, sourceOrder = 1, group = "v2" to 1),
            chapter(id = 90, number = 2.5, sourceOrder = 2, group = null),
            chapter(id = 12, number = 2.0, sourceOrder = 3, group = "v1" to 0),
            chapter(id = 11, number = 1.0, sourceOrder = 4, group = "v1" to 0),
        )

        chapters.sortedForReading(entry, MergedReading.Parts).map(EntryChapter::id) shouldBe
            listOf(11L, 12L, 90L, 21L, 22L)
        chapters.sortedForMergedDisplay(entry, MergedReading.Parts).map(EntryChapter::id) shouldBe
            listOf(22L, 21L, 90L, 12L, 11L)
    }

    @Test
    fun `runs of chapters without a volume stay between the volumes, whatever is hidden, and leave no false gaps`() {
        val entry = Entry.create().copy(
            id = 1L,
            chapterFlags = Entry.CHAPTER_SORT_ASC or Entry.CHAPTER_SORTING_NUMBER,
        )
        // Chapter 5 was listed without its volume, and chapters 1, 2 and 8 have no volume yet or any more
        val volumes = mapOf(3 to ("v2" to 1), 4 to ("v2" to 1), 6 to ("v2" to 1), 7 to ("v3" to 2))
        val chapters = (1..8).map { number ->
            chapter(number.toLong(), number.toDouble(), sourceOrder = 8L - number, group = volumes[number])
        }

        chapters.sortedForReading(entry, MergedReading.Parts).map(EntryChapter::id) shouldBe
            listOf(1L, 2L, 3L, 4L, 6L, 5L, 7L, 8L)
        chapters.missingChaptersCountByGroup() shouldBe 0
        val sections = chapters.chapterSections()
        listOf(1L, 5L, 8L).map(sections::getValue) shouldBe listOf(
            ChapterGroupId(1L, groupKey = null),
            ChapterGroupId(1L, groupKey = null, afterGroupKey = "v2"),
            ChapterGroupId(1L, groupKey = null, afterGroupKey = "v3"),
        )

        // With volume 2 read up to its last chapter and hidden, chapter 5 still follows what is left of it
        val shown = chapters.filterNot { it.id in setOf(3L, 4L) }
        shown.sortedForMergedDisplay(entry, MergedReading.Parts, complete = chapters).map(EntryChapter::id) shouldBe
            listOf(1L, 2L, 6L, 5L, 7L, 8L)
        shown.missingChaptersCountByGroup(complete = chapters) shouldBe 0
        // Hidden from the start, too, it isn't missing before what is left
        chapters.filter { it.id >= 7L }.missingChaptersCountByGroup(complete = chapters) shouldBe 0
    }

    private fun chapter(id: Long, number: Double, sourceOrder: Long, group: Pair<String, Int>?): EntryChapter {
        return EntryChapter.create().copy(
            id = id,
            entryId = 1L,
            chapterNumber = number,
            sourceOrder = sourceOrder,
            name = "Chapter $id",
            url = "/chapter/$id",
            groupKey = group?.first,
            groupPosition = group?.second,
        )
    }
}
