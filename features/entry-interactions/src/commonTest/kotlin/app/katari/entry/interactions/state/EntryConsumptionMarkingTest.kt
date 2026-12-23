package app.katari.entry.interactions.state

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository

class EntryConsumptionMarkingTest {

    @Test
    fun `undoing an unread mark brings places back but keeps what was read since`() = runTest {
        val halfRead = chapter(1L, read = false)
        val finished = chapter(2L, read = true)
        val readSince = chapter(3L, read = true)
        val before = listOf(place(halfRead, page = 7L), place(finished, page = 20L), place(readSince, page = 20L))
        val after = before.map { it.copy(locator = EMPTY, completed = false, locatorUpdatedAt = MARKED_AT) }
        val openedSince = after[2].copy(locator = page(3L), locatorUpdatedAt = MARKED_AT + 1)
        val stored = mutableListOf(after[0], after[1], openedSince)
        val children = mutableListOf(halfRead, finished.copy(read = false), readSince.copy(read = false))
        val marking = DefaultEntryConsumptionMarking(
            children = listOf(halfRead, finished, readSince),
            losesPlace = true,
            consumed = false,
            progressBefore = before.associateBy(EntryProgressState::identity),
            progressAfter = after.groupBy(EntryProgressState::chapterId),
            progress = progressRepository(stored, children),
            chapters = mockk<EntryChapterRepository> {
                coEvery { getChaptersByEntryIdsAwait(any(), any()) } answers { children.toList() }
            },
            finishConsumed = {},
        )

        marking.undo()

        stored.map { it.locator.position } shouldBe listOf(7L, 20L, 3L)
        children.map(EntryChapter::read) shouldBe listOf(false, true, false)
        // Newer than the marking, or a synced device would keep the marking over its undo
        (stored[0].locatorUpdatedAt > MARKED_AT) shouldBe true
    }

    /** Dates edits and mirrors completion onto the child as the database does. */
    private fun progressRepository(
        stored: MutableList<EntryProgressState>,
        children: MutableList<EntryChapter>,
    ) = mockk<EntryProgressRepository> {
        coEvery { getByChapterIds(any()) } answers {
            stored.filter { it.chapterId in firstArg<Collection<Long>>() }
        }
        coEvery { editAndSyncChild(any()) } answers {
            val edit = firstArg<EntryProgressState>()
            val index = stored.indexOfFirst { it.identity == edit.identity }
            stored[index] = stored[index].withEdit(edit)
            children.replaceAll { if (it.id == edit.chapterId) it.copy(read = stored[index].completed) else it }
            stored[index]
        }
    }

    private fun chapter(id: Long, read: Boolean) =
        EntryChapter.create().copy(id = id, entryId = 1L, url = "/$id", read = read)

    private fun place(chapter: EntryChapter, page: Long) = EntryProgressState(
        entryId = chapter.entryId,
        chapterId = chapter.id,
        resourceKey = chapter.url,
        locator = page(page),
        completed = chapter.read,
        locatorUpdatedAt = 1L,
        completionUpdatedAt = 1L,
    )

    private fun page(index: Long) = EntryProgressLocator(kind = "page", position = index)

    private companion object {
        val EMPTY = EntryProgressLocator(kind = "page")

        // Ahead of this device's clock, as a mark another device's position already outran would be
        val MARKED_AT = System.currentTimeMillis() + 60_000L
    }
}
