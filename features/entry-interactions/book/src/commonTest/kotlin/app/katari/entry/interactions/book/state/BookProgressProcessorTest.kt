package app.katari.entry.interactions.book.state

import app.katari.entry.interactions.book.migration.BOOK_PENDING_MIGRATION_CONTENT_KEY
import app.katari.entry.interactions.book.migration.bookPendingMigrationResourceKey
import app.katari.entry.interactions.state.EntryProgressSnapshot
import app.katari.entry.interactions.state.EntryProgressStateSnapshot
import eu.kanade.tachiyomi.source.entry.EntryType
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.progressResourceKey
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import kotlin.test.assertEquals

class BookProgressProcessorTest {
    @Test
    fun `restore resolves a blank chapter url through its durable progress key`() = runTest {
        val target = entry(id = 2L)
        val targetChapter = chapter(id = 21L, entryId = target.id, url = "")
        val restored = slot<List<EntryProgressState>>()
        val progressRepository = mockk<EntryProgressRepository> {
            coEvery { mergeAndSyncChildren(capture(restored)) } returns Unit
        }
        val chapterRepository = mockk<EntryChapterRepository> {
            coEvery { getChaptersByEntryIdAwait(target.id) } returns listOf(targetChapter)
        }
        val processor = BookProgressProcessor(progressRepository, chapterRepository)

        processor.restore(
            target,
            EntryProgressSnapshot(
                listOf(
                    EntryProgressStateSnapshot(
                        contentKey = BOOK_PENDING_MIGRATION_CONTENT_KEY,
                        resourceKey = bookPendingMigrationResourceKey(targetChapter.id),
                        sourceChildKey = targetChapter.progressResourceKey,
                        locator = EntryProgressLocator(kind = BOOK_PROGRESS_LOCATOR_KIND, progression = 0.2),
                    ),
                ),
            ),
        )

        assertEquals(targetChapter.id, restored.captured.single().chapterId)
    }

    private fun entry(id: Long): Entry = Entry.create().copy(
        id = id,
        source = id + 100,
        url = "/book-$id",
        title = "Book $id",
        type = EntryType.BOOK,
    )

    private fun chapter(
        id: Long,
        entryId: Long,
        url: String,
    ): EntryChapter = EntryChapter.create().copy(
        id = id,
        entryId = entryId,
        url = url,
        name = "Chapter",
    )
}
