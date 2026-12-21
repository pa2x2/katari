package app.katari.entry.interactions.book.library

import app.katari.entry.interactions.book.state.BOOK_PROGRESS_LOCATOR_KIND
import eu.kanade.tachiyomi.source.entry.EntryType
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterProgressSummary
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import kotlin.test.assertEquals

internal class BookLibraryProgressProviderTest {
    @Test
    fun `continue progress uses chapter progression and falls back to total progression for legacy locators`() {
        val chapter = chapter()
        val current = progress(
            chapter = chapter,
            locator = EntryProgressLocator(
                kind = BOOK_PROGRESS_LOCATOR_KIND,
                progression = 0.75,
                totalProgression = 0.01,
            ),
        )
        val legacy = progress(
            chapter = chapter,
            locator = EntryProgressLocator(kind = BOOK_PROGRESS_LOCATOR_KIND, totalProgression = 0.4),
        )

        assertEquals(0.75f, BookLibraryProgressProvider.evidence(entry(), unfinished(current)).inProgressFraction)
        assertEquals(0.4f, BookLibraryProgressProvider.evidence(entry(), unfinished(legacy)).inProgressFraction)
    }

    private fun unfinished(state: EntryProgressState) = EntryChapterProgressSummary(listOf(state), emptyList())

    private fun entry(): Entry = Entry.create().copy(
        id = 1L,
        source = 2L,
        url = "/book",
        title = "Book",
        type = EntryType.BOOK,
    )

    private fun chapter(): EntryChapter = EntryChapter.create().copy(
        id = 10L,
        entryId = 1L,
        url = "/chapter",
        name = "Chapter",
    )

    private fun progress(
        chapter: EntryChapter,
        locator: EntryProgressLocator,
    ): EntryProgressState = EntryProgressState(
        entryId = chapter.entryId,
        chapterId = chapter.id,
        resourceKey = "chapter",
        locator = locator,
        locatorUpdatedAt = 100L,
    )
}
