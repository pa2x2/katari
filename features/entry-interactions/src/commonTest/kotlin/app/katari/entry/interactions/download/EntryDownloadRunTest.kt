package app.katari.entry.interactions.download

import app.katari.core.platform.network.NetworkState
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.storage.service.StorageLocationState

@OptIn(ExperimentalCoroutinesApi::class)
class EntryDownloadRunTest {
    private val network = MutableStateFlow(wifi)
    private var storage: StorageLocationState = StorageLocationState.Ready

    @Test
    fun `downloads that fail because the storage location went away wait for it`() = runTest {
        val manga = EntryDownloadQueueRunnerFixture(EntryType.MANGA) { chapterId ->
            if (chapterId == 1L && storage == StorageLocationState.Ready) return@EntryDownloadQueueRunnerFixture
            storage = StorageLocationState.Gone
            error("No such directory")
        }
        listOf(1L, 2L, 3L).forEach(manga::enqueue)
        val (run, _) = downloadsOf(manga, backgroundScope)
        backgroundScope.launch { run.run() }
        advanceTimeBy(5_000)

        manga.completed shouldBe listOf(1L)
        manga.attempted shouldBe listOf(1L, 2L, 3L)
        manga.queue.value.flatMap { it.items }.map { it.state } shouldBe
            listOf(EntryDownloadState.QUEUE, EntryDownloadState.QUEUE)
    }

    @Test
    fun `only the downloads let over any network go on without Wi-Fi`() = runTest {
        network.value = wifi.copy(isMetered = true, countsAsWifi = false)
        val finish = CompletableDeferred<Unit>()
        val manga = EntryDownloadQueueRunnerFixture(EntryType.MANGA) { finish.await() }
        manga.enqueue(1)
        val (run, feature) = downloadsOf(manga, backgroundScope)
        val running = launch { run.run() }
        runCurrent()
        manga.attempted shouldBe emptyList()

        feature.allowAnyNetworkForQueue()
        runCurrent()
        manga.enqueue(2)
        finish.complete(Unit)
        runCurrent()

        manga.completed shouldBe listOf(1L)
        feature.state.first().waitingFor shouldBe EntryDownloadWait.Wifi

        network.value = wifi
        running.join()
        manga.completed shouldBe listOf(1L, 2L)
    }

    private fun downloadsOf(
        fixture: EntryDownloadQueueRunnerFixture,
        scope: CoroutineScope,
    ): Pair<EntryDownloadRun, EntryDownloadRuntimeFeature> {
        val conditions = EntryDownloadConditions(
            queue = fixture.queue,
            workController = mockk { every { requested } returns flowOf(true) },
            downloadPreferences = mockk { every { downloadOnlyOverWifi.changes() } returns flowOf(true) },
            network = mockk { every { state() } returns network },
            storage = mockk {
                // What is watched may lag behind the storage, which is asked again before downloads go
                every { locationStates() } returns flowOf(StorageLocationState.Ready)
                every { locationState() } answers { storage }
            },
            scope = scope,
        )
        val feature = DefaultEntryDownloadRuntimeFeature(
            applicableTypes = setOf(fixture.type),
            interaction = downloadInteraction(fixture),
            conditions = conditions,
            chapterRepository = mockk(),
            scope = scope,
        )
        return EntryDownloadRun(feature, conditions) to feature
    }

    private companion object {
        val wifi = NetworkState(hasNetwork = true, isOnline = true, isMetered = false, countsAsWifi = true)
    }
}
