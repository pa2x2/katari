package app.katari.library.update.unlock

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.ScheduledUnlock
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryUnlockCheckScheduleTest {

    // A chapter that opened while the app was closed waited for the next update of its series, or the next chapter to
    // open. Scheduling the missed check mustn't take the place of the one still ahead, nor repeat as the library changes.
    @Test
    fun `a check missed while the app was closed is made up for once at launch`() = runTest {
        val now = Clock.System.now().toEpochMilliseconds()
        val missed = unlock(entryId = 1, at = now - 1.days.inWholeMilliseconds)
        val ahead = unlock(entryId = 2, at = now + 1.days.inWholeMilliseconds)
        val unlocks = MutableStateFlow(listOf(missed, ahead))
        val scheduled = mutableListOf<Long?>()
        val chapters = mockk<EntryChapterRepository> { every { subscribeLibraryScheduledUnlocks() } returns unlocks }
        val schedule = mockk<LibraryUpdateSchedule> {
            coEvery { scheduleUnlockCheck(PROFILE, any()) } answers { scheduled += secondArg<Long?>() }
        }

        LibraryUnlockCheckSchedule(chapters, schedule, backgroundScope).warmUp()
        runCurrent()
        scheduled shouldBe listOf(missed.checkAt, ahead.checkAt)

        scheduled.clear()
        unlocks.value += unlock(entryId = 3, at = now + 2.days.inWholeMilliseconds)
        runCurrent()
        scheduled.shouldBeEmpty()
    }

    private fun unlock(entryId: Long, at: Long) = ScheduledUnlock(PROFILE, entryId, unlockAt = at, triedAt = 0)

    private companion object {
        const val PROFILE = 1L
    }
}
