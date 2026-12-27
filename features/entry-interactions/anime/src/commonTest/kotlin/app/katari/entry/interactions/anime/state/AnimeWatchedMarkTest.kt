package app.katari.entry.interactions.anime.state

import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.source.entry.PlaybackMarkerKind
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeWatchedMarkTest {

    @Test
    fun `credits end an episode only when no more than a short scene of story is left`() {
        fun mark(vararg markers: PlaybackMarker) = watchedMarkMs(durationMs = 1_440_000L, markers.toList())
        fun credits(startMs: Long, endMs: Long) = PlaybackMarker(startMs, endMs, PlaybackMarkerKind.OUTRO)

        // A scene of 90 s, then a preview of 60 s
        mark(
            credits(1_200_000L, 1_290_000L),
            PlaybackMarker(1_380_000L, 1_440_000L, PlaybackMarkerKind.PREVIEW),
        ) shouldBe 1_200_000L
        // The story goes on for 10 minutes, so the credits that end the episode count
        mark(credits(750_000L, 840_000L), credits(1_400_000L, 1_440_000L)) shouldBe 1_400_000L
        // Times of a longer cut lie past the end
        mark(credits(1_500_000L, 1_590_000L)) shouldBe 1_320_000L
        // Over story up to the last frame, which playback can stop just short of
        mark(PlaybackMarker(1_350_000L, 1_440_000L, PlaybackMarkerKind.MIXED_OUTRO)) shouldBe 1_439_000L
    }
}
