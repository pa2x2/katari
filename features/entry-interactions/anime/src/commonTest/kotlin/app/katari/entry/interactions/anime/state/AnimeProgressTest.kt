package app.katari.entry.interactions.anime.state

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeProgressTest {

    @Test
    fun `only an episode being watched again keeps its place, not one left halfway and marked as watched by hand`() {
        fun place(positionMs: Long, placedAt: Long, markedAt: Long) = animeProgressState(
            entryId = 1L,
            chapterId = 1L,
            resourceKey = "/1",
            positionMs = positionMs,
            durationMs = 100_000L,
            completed = true,
            locatorUpdatedAt = placedAt,
            completionUpdatedAt = markedAt,
        ).placeIn(series = emptyList())

        place(positionMs = 50_000L, placedAt = 200L, markedAt = 100L) shouldBe 50_000L
        place(positionMs = 50_000L, placedAt = 100L, markedAt = 200L) shouldBe 0L
        place(positionMs = 100_000L, placedAt = 200L, markedAt = 100L) shouldBe 0L
    }

    @Test
    fun `an episode left in credits that start early is finished, not being watched again`() {
        fun state(watchedMarkMs: Long?) = animeProgressState(
            entryId = 1L,
            chapterId = 1L,
            resourceKey = "/1",
            positionMs = 86_000L,
            durationMs = 100_000L,
            completed = true,
            locatorUpdatedAt = 200L,
            completionUpdatedAt = 100L,
            watchedMarkMs = watchedMarkMs,
        )

        state(watchedMarkMs = 85_000L).isWatchedAgain shouldBe false
        // Saved by a version that marked every episode at 90%
        state(watchedMarkMs = null).isWatchedAgain shouldBe true
    }
}
