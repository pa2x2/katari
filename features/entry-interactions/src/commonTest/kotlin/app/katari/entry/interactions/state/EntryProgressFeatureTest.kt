package app.katari.entry.interactions.state

import app.katari.entry.interactions.media.session.EntryMediaSessionEvent
import app.katari.entry.interactions.runtime.DefaultEntryInteractions
import app.katari.entry.interactions.runtime.EntryInteractions
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryProgressRepository

class EntryProgressFeatureTest {
    private val source = Entry.create().copy(id = 7L, type = EntryType.BOOK)

    @Test
    fun `media progress preserves existing locator extensions while incoming keys win`() = runTest {
        val child = EntryChapter.create().copy(id = 9L, entryId = source.id, url = "/chapter-1")
        val current = EntryProgressState(
            entryId = source.id,
            chapterId = child.id,
            resourceKey = child.url,
            locator = EntryProgressLocator(
                kind = "book",
                extensions = JsonObject(
                    mapOf(
                        "future.extension" to JsonPrimitive("preserved"),
                        "book.location" to JsonPrimitive("old"),
                    ),
                ),
            ),
        )
        val incoming = current.copy(
            locator = current.locator.copy(
                extensions = JsonObject(mapOf("book.location" to JsonPrimitive("new"))),
            ),
        )
        val recorded = slot<EntryProgressState>()
        val repository = mockk<EntryProgressRepository> {
            coEvery { get(source.id, "", child.url) } returns current
            coEvery { editAndSyncChild(capture(recorded)) } answers { recorded.captured }
        }
        val feature = featureFor(DefaultEntryInteractions(), repository)

        val _ = feature.recordMediaProgress(
            EntryMediaSessionEvent.Progressed(
                visibleEntry = source,
                child = child,
                progress = incoming,
                fraction = null,
                preserveLocatorExtensions = true,
            ),
        )

        recorded.captured.locator.extensions shouldBe JsonObject(
            mapOf(
                "future.extension" to JsonPrimitive("preserved"),
                "book.location" to JsonPrimitive("new"),
            ),
        )
    }

    private fun featureFor(
        interactions: EntryInteractions,
        repository: EntryProgressRepository = mockk(relaxed = true),
    ): EntryProgressFeature {
        return DefaultEntryProgressFeature(
            applicableTypes = emptySet(),
            migrationTypes = emptySet(),
            interaction = interactions.progress,
            repository = repository,
            getEntryWithChapters = mockk(relaxed = true),
            globalLibraryPreferences = mockk(relaxed = true),
        )
    }
}
