package app.katari.entry.interactions.media.session

import app.katari.entry.interactions.download.EntryDownloadLifecycleEvent
import app.katari.entry.interactions.download.EntryDownloadLifecycleFeature
import app.katari.entry.interactions.history.EntryHistoryFeature
import app.katari.entry.interactions.state.EntryProgressFeature
import eu.kanade.tachiyomi.source.entry.EntryType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryRepository

class DefaultEntryMediaSessionFeatureTest {
    @Test
    fun `an incognito source records no progress or history but still drives downloads`() = runTest {
        val event = progressedEvent()
        val repository = mockk<EntryRepository> {
            coEvery { getEntryById(event.child.entryId) } returns event.visibleEntry
        }
        val progress = mockk<EntryProgressFeature>(relaxed = true)
        val downloads = mockk<EntryDownloadLifecycleFeature>(relaxed = true)
        val history = mockk<EntryHistoryFeature>(relaxed = true)
        val types = setOf(EntryType.MANGA)
        val feature = DefaultEntryMediaSessionFeature(
            types = EntryMediaSessionTypes(
                mediaSession = types,
                progress = types,
                download = types,
                translateAhead = emptySet(),
            ),
            incognitoState = { sourceId -> sourceId == event.visibleEntry.source },
            entryRepository = { repository },
            progress = { progress },
            downloads = { downloads },
            history = { history },
            translateAhead = { error("Translate ahead does not apply") },
            settledListeners = { emptySet() },
        )

        val _ = feature.onEvent(event)

        coVerify(exactly = 0) { val _ = progress.recordMediaProgress(any()) }
        coVerify(exactly = 0) { history.record(any(), any()) }
        coVerify { val _ = downloads.onEvent(any<EntryDownloadLifecycleEvent.Progressed>()) }
    }

    private fun progressedEvent(): EntryMediaSessionEvent.Progressed {
        val entry = Entry.create().copy(id = 91L, source = 17L, type = EntryType.MANGA)
        val child = EntryChapter.create().copy(id = 92L, entryId = entry.id, url = "/child", chapterNumber = 3.0)
        return EntryMediaSessionEvent.Progressed(
            visibleEntry = entry,
            child = child,
            progress = EntryProgressState(
                entryId = entry.id,
                chapterId = child.id,
                resourceKey = child.url,
                locator = EntryProgressLocator(kind = "page", progression = 1.0),
                completed = true,
                locatorUpdatedAt = 2_000L,
                completionUpdatedAt = 2_000L,
            ),
            fraction = 1.0,
            activity = EntryMediaSessionActivity(
                sessionId = "session",
                sequence = 0L,
                startedAtEpochMillis = 1_000L,
                recordedAtEpochMillis = 2_000L,
                durationMillis = 1_000L,
                timeZoneId = "UTC",
            ),
        )
    }
}
