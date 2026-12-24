package app.katari.entry.interactions.chapterwork.download

import app.katari.entry.interactions.download.EntryDownloadInteraction
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository

@OptIn(ExperimentalCoroutinesApi::class)
class EntryChapterWorkDownloadChainingTest {
    private val queue = MutableStateFlow(emptyList<QueuedChapterWork>())
    private val openProfile = MutableStateFlow(1L)
    private val downloaded = mutableSetOf<Long>()
    private val downloadChanges = MutableSharedFlow<Unit>()
    private val downloadUpdates = MutableSharedFlow<EntryDownloadStatus>()
    private var starts = 0

    @Test
    fun `a chapter found on disk is worked on though no download of it was told to finish`() = runTest {
        launchChaining()
        queue.value = listOf(waiting(chapterId = 5, profileId = 1))
        runCurrent()
        starts shouldBe 0

        downloaded += 5
        downloadChanges.emit(Unit)
        runCurrent()

        queue.value.single().state shouldBe QueuedChapterWork.State.Queued
        starts shouldBe 1
    }

    @Test
    fun `chapters whose download ends while another profile is open don't wait forever`() = runTest {
        launchChaining()
        queue.value = listOf(waiting(chapterId = 5, profileId = 1), waiting(chapterId = 6, profileId = 1))
        openProfile.value = 2
        runCurrent()

        downloaded += 5
        downloadChanges.emit(Unit)
        downloadUpdates.emit(EntryDownloadStatus(EntryType.MANGA, chapterId = 6, EntryDownloadState.ERROR))
        runCurrent()
        queue.value.map { it.state } shouldBe
            listOf(QueuedChapterWork.State.Queued, QueuedChapterWork.State.Failed)
        starts shouldBe 0

        // The work ends with the queue of the profile that was open, so opening this one has to start it again
        openProfile.value = 1
        runCurrent()
        starts shouldBe 1
    }

    private fun TestScope.launchChaining() {
        val download = mockk<EntryDownloadInteraction> {
            every { isInitializing } returns flowOf(false)
            every { changes } returns downloadChanges
            every { updates() } returns downloadUpdates
            every { queueState } returns flowOf(emptyList())
            every { getDownloadedChapterIds(any(), any()) } answers {
                secondArg<List<EntryChapter>>().map { it.id }.filterTo(HashSet()) { it in downloaded }
            }
        }
        val entries = mockk<EntryRepository> {
            coEvery { getEntryById(any(), any()) } answers {
                Entry.create().copy(id = firstArg(), profileId = secondArg())
            }
        }
        val chapters = mockk<EntryChapterRepository> {
            coEvery { getChaptersByEntryIdAwait(any(), any()) } returns
                listOf(5L, 6L).map { EntryChapter.create().copy(id = it, entryId = ENTRY_ID) }
        }
        val chaining = EntryChapterWorkDownloadChaining(repository(), download, entries, chapters) { starts++ }
        backgroundScope.launch { chaining.run() }
        runCurrent()
    }

    private fun repository() = mockk<EntryChapterWorkQueueRepository> {
        val open: Flow<List<QueuedChapterWork>> =
            combine(queue, openProfile) { items, profile -> items.filter { it.profileId == profile } }
        every { subscribeAll() } returns open
        coEvery { getAll() } coAnswers { open.first() }
        coEvery { getByChapters(any()) } answers {
            queue.value.filter { it.chapterId in firstArg<Collection<Long>>() }
        }
        every { subscribeWaitingForDownload() } returns
            queue.map { items -> items.filter { it.state == QueuedChapterWork.State.WaitingForDownload } }
        coEvery { setState(any(), any(), any(), any()) } answers {
            queue.update { items ->
                items.map { if (it.chapterId == secondArg()) it.copy(state = thirdArg(), failure = arg(3)) else it }
            }
        }
    }

    private fun waiting(chapterId: Long, profileId: Long) = QueuedChapterWork(
        kind = "translation",
        chapterId = chapterId,
        entryId = ENTRY_ID,
        profileId = profileId,
        position = chapterId,
        state = QueuedChapterWork.State.WaitingForDownload,
        failure = null,
        setup = "setup",
        queuedAt = 0,
    )

    private companion object {
        const val ENTRY_ID = 7L
    }
}
