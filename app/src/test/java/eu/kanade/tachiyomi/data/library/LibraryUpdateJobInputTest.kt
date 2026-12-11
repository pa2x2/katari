package eu.kanade.tachiyomi.data.library

import androidx.work.workDataOf
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibraryUpdateJobInputTest {

    @Test
    fun `updates an older version queued keep their scope, profile and automatic mark`() {
        val scoped = workDataOf(
            "profile" to 2L,
            "category" to 7L,
            "source" to 1234567890123L,
            "entry_type" to "ANIME",
            "selection" to "selection-1",
            "skipped_of_latest" to true,
        )
        libraryUpdateInputOf(scoped, setOf("LibraryUpdate", "LibraryUpdate-auto"), activeProfileId = 1L) shouldBe
            LibraryUpdateInput(
                profileId = 2L,
                automatic = true,
                categoryId = 7L,
                sourceId = 1234567890123L,
                entryType = EntryType.ANIME,
                selectionName = "selection-1",
                skippedOfLatest = true,
            )

        val beforeProfiles = workDataOf("category" to 7L)
        libraryUpdateInputOf(beforeProfiles, setOf("LibraryUpdate"), activeProfileId = 1L) shouldBe
            LibraryUpdateInput(profileId = 1L, categoryId = 7L)
        libraryUpdateProfileIdOf(beforeProfiles, activeProfileId = 1L) shouldBe 1L
    }
}
