package app.katari.desktop.library

import app.katari.desktop.storage.DesktopAppPrivateDirectories
import app.katari.desktop.storage.TemporaryDesktopDirectories
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.PersistedWork
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateSelectionFile
import eu.kanade.tachiyomi.data.library.queue.WorkChainLibraryUpdateQueue
import io.kotest.matchers.collections.shouldBeEmpty
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class InProcessLibraryUpdateWorkChainTest {

    @TempDir
    lateinit var directory: Path

    // Only an update's run deletes the selection it was handed, and an update taken out while it waits never runs, so
    // its selection file stayed behind for good.
    @Test
    fun `an update taken out while it waits leaves no selection behind`() = runTest {
        val directories = TemporaryDesktopDirectories(directory)
        val selectionFile = LibraryUpdateSelectionFile(DesktopAppPrivateDirectories(directories))
        val queue = mockk<WorkChainLibraryUpdateQueue>()
        coEvery { queue.runUpdate(any(), any(), any(), any()) } coAnswers { awaitCancellation() }
        val work = InProcessWork(backgroundScope, mockk(), PersistedWork(directories))
        val chain = InProcessLibraryUpdateWorkChain(work, lazyOf(queue), selectionFile)
        val _ = chain.append(LibraryUpdateInput(profileId = 1L))
        val selection = selectionFile.write(listOf(5L))
        val _ = chain.append(LibraryUpdateInput(profileId = 2L, selectionName = selection))
        testScheduler.runCurrent()

        chain.remove(chain.currentUpdates().single { it.profileId == 2L })

        selectionFile.read(selection).shouldBeEmpty()
    }
}
