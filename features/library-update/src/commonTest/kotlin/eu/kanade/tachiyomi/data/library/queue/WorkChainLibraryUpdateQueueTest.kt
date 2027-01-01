package eu.kanade.tachiyomi.data.library.queue

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.QueuedWork
import app.katari.profiles.core.Profile
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateSelectionFile
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.domain.library.update.model.LibraryUpdateState
import java.io.File

/** The rules every platform's library update queue follows, over a chain that runs one update at a time. */
class WorkChainLibraryUpdateQueueTest {

    @TempDir
    lateinit var files: File

    private val selections by lazy { LibraryUpdateSelectionFile(TempDirectories(files)) }
    private val chain by lazy { LibraryUpdateWorkChain(OneAtATimeWork(), selections) }
    private val active = MutableActiveProfile()
    private val queue by lazy {
        WorkChainLibraryUpdateQueue(
            chain = chain,
            runFactory = mockk(),
            selectionFile = selections,
            profileDatabase = mockk {
                coEvery { getProfileById(MAIN) } returns profile(MAIN, "Main")
                coEvery { getProfileById(KIDS) } returns profile(KIDS, "Kids")
            },
            activeProfileProvider = active,
            chapterRepository = mockk(),
        )
    }

    // A second profile's update has to wait for the running one rather than run beside it, and say whose it waits for.
    @Test
    fun `another profile's update waits behind the running one`() = runTest {
        active.activeProfileId = MAIN
        queue.startNow() shouldBe LibraryUpdateStart.Started("0")
        active.activeProfileId = KIDS
        queue.startNow() shouldBe LibraryUpdateStart.Queued("1", "Main")

        queue.stateFlow(KIDS).first() shouldBe LibraryUpdateState.Waiting("Main")
        chain.currentUpdates().map { it.profileId to it.isRunning } shouldBe listOf(MAIN to true, KIDS to false)
    }

    // Starting an update for a profile that has one running or waiting, from any entry point, must not queue another
    // run of the same library, and a selection it turns away must not leave its file behind.
    @Test
    fun `a profile's update is queued only once, running or waiting`() = runTest {
        active.activeProfileId = KIDS
        val _ = queue.startNow()
        active.activeProfileId = MAIN
        val _ = queue.startNow()

        queue.startNow() shouldBe LibraryUpdateStart.AlreadyQueued
        queue.startSelection(listOf(1L, 2L)) shouldBe LibraryUpdateStart.AlreadyQueued
        queue.startAutomatic(KIDS)

        chain.currentUpdates().map { it.profileId } shouldBe listOf(KIDS, MAIN)
        selectionsLeft().shouldBeEmpty()
    }

    // Stopping a waiting update has to take it out of the queue, or the profile would count as queued and could never
    // be updated again, while the running update of another profile goes on. Only an update's run deletes the selection
    // it was handed, and a waiting one never runs, so its selection has to go with it.
    @Test
    fun `stopping a waiting update clears its profile from the queue`() = runTest {
        active.activeProfileId = MAIN
        val _ = queue.startNow()
        active.activeProfileId = KIDS
        val _ = queue.startSelection(listOf(1L))

        queue.stop(KIDS)

        queue.stateFlow(KIDS).first() shouldBe null
        chain.currentUpdates().map { it.profileId to it.isRunning } shouldBe listOf(MAIN to true)
        selectionsLeft().shouldBeEmpty()
        queue.startNow() shouldBe LibraryUpdateStart.Queued("2", "Main")
    }

    private fun selectionsLeft(): List<File> =
        files.resolve("library_update_selection").listFiles().orEmpty().toList()

    /** Keeps the guarantees of every [BackgroundWork] for work of one name: the first runs, the rest wait in order. */
    private class OneAtATimeWork : BackgroundWork by mockk() {
        private val works = MutableStateFlow<List<QueuedWork>>(emptyList())
        private var added = 0

        override fun works(kind: String): Flow<List<QueuedWork>> = works

        override suspend fun currentWorks(kind: String): List<QueuedWork> = works.value

        @IgnorableReturnValue
        override fun enqueue(name: String, policy: ExistingWorkPolicy, request: BackgroundWorkRequest): String {
            val id = "${added++}"
            works.value = (works.value + QueuedWork(id, request.input, queuedAt = added.toLong(), isRunning = false))
                .runningFirst()
            return id
        }

        override suspend fun remove(id: String) {
            works.value = works.value.filter { it.id != id }.runningFirst()
        }

        private fun List<QueuedWork>.runningFirst() = mapIndexed { index, work -> work.copy(isRunning = index == 0) }
    }

    private class MutableActiveProfile : ActiveProfileProvider {
        override var activeProfileId: Long = MAIN
        override val activeProfileIdFlow: Flow<Long>
            get() = MutableStateFlow(activeProfileId)
    }

    private class TempDirectories(root: File) : AppPrivateDirectories {
        override val cache: Path = root.toOkioPath()
        override val files: Path = root.toOkioPath()
        override val noBackupFiles: Path = root.toOkioPath()
    }

    private companion object {
        const val MAIN = 1L
        const val KIDS = 2L

        fun profile(id: Long, name: String) = Profile(
            id = id,
            uuid = "uuid-$id",
            name = name,
            colorSeed = 0,
            position = id,
            requiresAuth = false,
            isArchived = false,
        )
    }
}
