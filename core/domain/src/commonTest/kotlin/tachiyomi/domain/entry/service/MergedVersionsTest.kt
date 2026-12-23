package tachiyomi.domain.entry.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

class MergedVersionsTest {

    @Test
    fun `a versions merge reads on from the title being read, filling the chapters it lacks in their place`() {
        val entry = Entry.create().copy(id = EN, chapterFlags = Entry.CHAPTER_SORT_DESC or Entry.CHAPTER_SORTING_NUMBER)
        // FR, merged after EN, has an extra chapter between 2 and 3 and goes further; EN is read up to 3
        val chapters = listOf(
            chapter(id = 11, member = EN, number = 1.0, read = true),
            chapter(id = 12, member = EN, number = 2.0, read = true),
            chapter(id = 13, member = EN, number = 3.0, read = true),
            chapter(id = 21, member = FR, number = 1.0),
            chapter(id = 22, member = FR, number = 2.0),
            chapter(id = 25, member = FR, number = 2.5),
            chapter(id = 23, member = FR, number = 3.0),
            chapter(id = 24, member = FR, number = 4.0),
        )
        val reading = MergedReading(MergeKind.VERSIONS, readingMemberId = EN)

        chapters.sortedForReading(entry, reading).map(EntryChapter::id) shouldBe listOf(11L, 12L, 25L, 13L, 24L)
        // FR's 2.5 sits before the last chapter read, so Continue goes on after it rather than back
        chapters.firstToContinue(entry, reading)?.id shouldBe 24L
    }

    @Test
    fun `reading a chapter only another title has leaves reading in the title it was in`() {
        val entry = Entry.create().copy(id = EN, chapterFlags = Entry.CHAPTER_SORTING_NUMBER)
        val chapters = listOf(
            chapter(id = 11, member = EN, number = 1.0),
            chapter(id = 13, member = EN, number = 3.0),
            chapter(id = 21, member = FR, number = 1.0),
            chapter(id = 22, member = FR, number = 2.0),
            chapter(id = 23, member = FR, number = 3.0),
        )
        // Chapter 1 was read in EN, then Continue offered FR's 2, which EN lacks
        val progress =
            listOf(progress(member = EN, chapterId = 11, at = 1), progress(member = FR, chapterId = 22, at = 2))

        chapters.readingMemberId(entry, progress) shouldBe EN
        val viewingFillIn = MergedReading.viewing(MergeKind.VERSIONS, entry, chapters, progress, open = chapters[3])
        chapters.sortedForReading(entry, viewingFillIn).map(EntryChapter::id) shouldBe listOf(11L, 22L, 13L)
        // Opening FR's copy of a chapter EN has too is a choice, and reading goes on in FR
        val chosen = progress + progress(member = FR, chapterId = 23, at = 3)
        chapters.readingMemberId(entry, chosen) shouldBe FR
    }

    @Test
    fun `a chapter left halfway in another title doesn't pull reading back to that title`() {
        val entry = Entry.create().copy(id = EN, chapterFlags = Entry.CHAPTER_SORTING_NUMBER)
        fun next(enRead: Set<Int>, enHas: Set<Int> = setOf(1, 2, 3, 4)): Long? {
            val chapters =
                enHas.map { chapter(id = 10L + it, member = EN, number = it.toDouble(), read = it in enRead) } +
                    (1..4).map { chapter(id = 20L + it, member = FR, number = it.toDouble(), read = it in enRead) }
            // Chapter 2 was left halfway in FR, then 1 opened in EN
            val progress =
                listOf(progress(member = FR, chapterId = 22, at = 1), progress(member = EN, chapterId = 11, at = 2))
            val reading = MergedReading.fromProgress(MergeKind.VERSIONS, entry, chapters, progress)
            return chapters.chapterToContinue(entry, reading, begun = listOf(22))?.id
        }

        next(enRead = setOf(1)) shouldBe 12L
        next(enRead = setOf(1, 3)) shouldBe 14L
        // Nothing is left after 4, yet 2 still waits to be read
        next(enRead = setOf(1, 3, 4)) shouldBe 12L
        next(enRead = setOf(1, 3), enHas = setOf(1, 3, 4)) shouldBe 22L
    }

    @Test
    fun `marking an old chapter as unread leaves reading in the title it was in`() {
        val entry = Entry.create().copy(id = EN, chapterFlags = Entry.CHAPTER_SORTING_NUMBER)
        val chapters =
            listOf(chapter(id = 11, member = EN, number = 1.0), chapter(id = 21, member = FR, number = 1.0)) +
                listOf(chapter(id = 12, member = EN, number = 2.0), chapter(id = 22, member = FR, number = 2.0))
        val cleared = progress(member = EN, chapterId = 11, at = 5)
            .copy(locator = EntryProgressLocator(kind = "page"), completionUpdatedAt = 5)

        listOf(cleared, cleared.copy(completed = true, completionUpdatedAt = 6)).forEach {
            chapters.readingMemberId(entry, listOf(progress(member = FR, chapterId = 22, at = 1), it)) shouldBe FR
        }
    }

    private fun progress(member: Long, chapterId: Long, at: Long) = EntryProgressState(
        entryId = member,
        chapterId = chapterId,
        resourceKey = "chapter:$chapterId",
        locator = EntryProgressLocator(kind = "page", position = 1),
        locatorUpdatedAt = at,
    )

    private fun chapter(id: Long, member: Long, number: Double, read: Boolean = false): EntryChapter {
        return EntryChapter.create().copy(
            id = id,
            entryId = member,
            chapterNumber = number,
            // Sources list newest first
            sourceOrder = -number.toLong(),
            name = "Chapter $number",
            url = "/$member/$id",
            read = read,
        )
    }

    private companion object {
        const val EN = 1L
        const val FR = 2L
    }
}
