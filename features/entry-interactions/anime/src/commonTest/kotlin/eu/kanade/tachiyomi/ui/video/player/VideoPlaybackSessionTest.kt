package eu.kanade.tachiyomi.ui.video.player

import app.katari.entry.interactions.anime.state.animeProgressState
import app.katari.entry.interactions.anime.state.positionMs
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class VideoPlaybackSessionTest {

    @Test
    fun `watching a finished episode again from the start keeps it watched`() {
        val session = VideoPlaybackSession(entryId = 3L, chapterId = 7L, resourceKey = "/episode", now = { 8_000L })
        session.restore(
            animeProgressState(
                entryId = 3L,
                chapterId = 7L,
                resourceKey = "/episode",
                positionMs = 95_000L,
                durationMs = 100_000L,
                completed = true,
                locatorUpdatedAt = 7_000L,
                completionUpdatedAt = 7_000L,
            ),
        )

        val snapshot = session.snapshot(positionMs = 20_000L, durationMs = 100_000L, markers = emptyList())!!

        snapshot.progressState.completed shouldBe true
        snapshot.progressState.locatorUpdatedAt shouldBe 8_000L
        snapshot.progressState.completionUpdatedAt shouldBe 0L
        snapshot.completedNow shouldBe false
    }

    @Test
    fun `a video left paused does not save its place again as if it were watched just now`() {
        val session = VideoPlaybackSession(entryId = 3L, chapterId = 7L, resourceKey = "/episode", now = { 8_000L })
        session.restore(positionMs = 20_000L)

        fun save(positionMs: Long, activeDurationMs: Long) = session
            .snapshot(positionMs, durationMs = 100_000L, markers = emptyList(), activeDurationMs = activeDurationMs)
            ?.progressState?.positionMs

        save(positionMs = 20_040L, activeDurationMs = 0L) shouldBe null
        save(positionMs = 25_000L, activeDurationMs = 5_000L) shouldBe 25_000L
        save(positionMs = 25_000L, activeDurationMs = 0L) shouldBe null
        // Seeking while paused is the person's doing
        save(positionMs = 60_000L, activeDurationMs = 0L) shouldBe 60_000L
    }
}
