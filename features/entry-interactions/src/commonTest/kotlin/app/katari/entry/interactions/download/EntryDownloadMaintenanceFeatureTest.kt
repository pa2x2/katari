package app.katari.entry.interactions.download

import app.katari.entry.interactions.download.host.EntryOtherProfile
import app.katari.entry.interactions.download.maintenance.SharedEntryDownloads
import app.katari.entry.interactions.merge.EntryMergeDownloadOwners
import app.katari.entry.interactions.runtime.DefaultEntryInteractions
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

class EntryDownloadMaintenanceFeatureTest {
    private val entry = Entry.create().copy(id = 7L, type = EntryType.BOOK)

    @Test
    fun `removal stays incomplete when deletion fails or downloads remain`() = runTest {
        val failedDeletion = entry
        val remainingDownloads = entry.copy(id = 8L, url = "/member")
        val processor = processor()
        // A failed deletion can evict the cache, so its owner no longer reports downloads afterwards.
        every { processor.hasDownloads(failedDeletion) } returnsMany listOf(true, false)
        coEvery { processor.deleteEntryDownloads(failedDeletion) } returns false
        every { processor.hasDownloads(remainingDownloads) } returns true
        val feature = featureFor(processor, owners = listOf(failedDeletion, remainingDownloads))
        val plan = (feature.prepareRemoval(entry) as EntryDownloadRemovalPreparation.Prepared).plan

        feature.applyRemoval(plan) shouldBe
            EntryDownloadMaintenanceResult.Incomplete(listOf(failedDeletion, remainingDownloads))
    }

    @Test
    fun `files another profile needs stay, unless the person asks to delete them`() = runTest {
        val inOtherLibrary = entry.copy(id = 20L, profileId = 2L, favorite = true)
        val openedElsewhere = inOtherLibrary.copy(id = 21L, favorite = false)
        val listedElsewhere = inOtherLibrary.copy(id = 22L, favorite = false)
        val opened = setOf(openedElsewhere)

        filesDeleted(stored = null, others = listOf(inOtherLibrary), opened) shouldBe false
        filesDeleted(stored = null, others = listOf(openedElsewhere), opened) shouldBe false
        filesDeleted(stored = null, others = listOf(listedElsewhere), opened) shouldBe true

        val leftLibrary = entry.copy(favorite = false)
        filesDeleted(stored = leftLibrary, others = listOf(inOtherLibrary), opened) shouldBe false
        filesDeleted(stored = leftLibrary, others = listOf(openedElsewhere), opened) shouldBe true

        val stillInLibrary = entry.copy(favorite = true)
        filesDeleted(stored = stillInLibrary, others = listOf(inOtherLibrary), opened) shouldBe true
    }

    @Test
    fun `questions name an unlocked profile with the title and never tell whether a locked one has it`() = runTest {
        val mine = entry.copy(profileId = 1L, favorite = true)
        val family = mine.copy(id = 20L, profileId = 2L)
        val private = mine.copy(id = 21L, profileId = 3L)
        val open = listOf(EntryOtherProfile(id = 2L, name = "Family", isLocked = false))
        val withLocked = open + EntryOtherProfile(id = 3L, name = "Private", isLocked = true)

        val named = DownloadSharing(profiles = listOf("Family"), anyLocked = false)
        asking(others = listOf(family), open).sharing(listOf(mine)) shouldBe named
        asking(others = listOf(family), open).downloadsLeavingWith(listOf(mine)) shouldBe
            EntryLeavingDownloads(deletable = 0, staying = 3, sharing = named)

        val unsaid = DownloadSharing(profiles = emptyList(), anyLocked = true)
        listOf(emptyList(), listOf(private)).forEach { others ->
            asking(others, withLocked).sharing(listOf(mine)) shouldBe unsaid
            asking(others, withLocked).downloadsLeavingWith(listOf(mine)) shouldBe
                EntryLeavingDownloads(deletable = 3, staying = 0, sharing = unsaid)
        }
    }

    /** The feature where [entry] has three downloads that [others] use too. */
    private fun asking(others: List<Entry>, otherProfiles: List<EntryOtherProfile>) =
        featureFor(processor(), shared = sharedDownloads(others = others), otherProfiles = otherProfiles)

    /** Whether removing the downloads of [entry] deletes files, when its row is now [stored]. */
    private suspend fun filesDeleted(stored: Entry?, others: List<Entry>, opened: Set<Entry>): Boolean {
        val processor = processor()
        var deleted = false
        every { processor.hasDownloads(entry) } answers { !deleted }
        coEvery { processor.deleteEntryDownloads(entry) } answers {
            deleted = true
            true
        }
        val feature = featureFor(processor, shared = sharedDownloads(stored, others, opened))
        feature.applyRemoval(EntryDownloadRemovalPlan(listOf(entry))) shouldBe EntryDownloadMaintenanceResult.Performed
        return deleted
    }

    private fun sharedDownloads(
        stored: Entry? = null,
        others: List<Entry> = emptyList(),
        opened: Set<Entry> = emptySet(),
    ) = SharedEntryDownloads(
        entryRepository = mockk {
            coEvery { getEntryById(any(), any()) } returns stored
            coEvery { getEntriesSharingDownloads(any()) } returns others
        },
        chapterRepository = mockk {
            coEvery { getChaptersByEntryIdAwait(any(), any()) } returns emptyList()
            opened.forEach {
                coEvery { getChaptersByEntryIdAwait(it.id, any()) } returns listOf(EntryChapter.create())
            }
        },
    )

    private fun featureFor(
        processor: EntryDownloadProcessor,
        owners: List<Entry> = listOf(entry),
        shared: SharedEntryDownloads = sharedDownloads(),
        otherProfiles: List<EntryOtherProfile> = emptyList(),
    ): EntryDownloadMaintenanceFeature {
        return DefaultEntryDownloadMaintenanceFeature(
            types = setOf(EntryType.BOOK),
            interaction = DefaultEntryInteractions(downloadProcessors = mapOf(EntryType.BOOK to processor)).download,
            ownership = mockk {
                coEvery { resolveDownloadOwners(any()) } returns EntryMergeDownloadOwners(
                    profileId = entry.profileId,
                    visibleEntryId = entry.id,
                    orderedOwners = owners,
                )
            },
            shared = shared,
            runtime = mockk { coEvery { downloadCounts(any()) } returns mapOf(entry.id to 3) },
            otherProfiles = mockk { coEvery { get() } returns otherProfiles },
        )
    }

    private fun processor(): EntryDownloadProcessor {
        return mockk(relaxed = true) {
            every { changes } returns emptyFlow()
            every { isInitializing } returns flowOf(false)
            every { isRunning } returns flowOf(false)
            every { queueState } returns flowOf(emptyList())
            every { warnings } returns emptyFlow()
            every { updates() } returns emptyFlow()
            coEvery { runDownloadsUntilIdle(any()) } returns Unit
            coEvery { deleteEntryDownloads(any()) } returns true
        }
    }
}
