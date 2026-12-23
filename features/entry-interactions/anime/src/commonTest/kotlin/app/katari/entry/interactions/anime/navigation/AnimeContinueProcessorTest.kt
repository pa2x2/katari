package app.katari.entry.interactions.anime.navigation

import app.katari.entry.interactions.anime.state.animeProgressState
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergeKind

class AnimeContinueProcessorTest {

    // Continue is given the unwatched episodes only, so the one watched last is missing from them once it is finished
    @Test
    fun `an episode begun earlier waits behind the one watched last and the one after it`() {
        fun next(sixFinished: Boolean) = AnimeContinueProcessor.findNext(
            entry = Entry.create().copy(id = 1L, type = EntryType.ANIME),
            chapters = listOf(6, 7, 8).filterNot { sixFinished && it == 6 }.map(::episode),
            progressStates = listOf(
                progress(episode = 8, positionMs = 10_000L, watchedAt = 100L, completed = false),
                progress(episode = 6, positionMs = 95_000L, watchedAt = 200L, completed = sixFinished),
            ),
            mergeKind = MergeKind.PARTS,
        )?.id

        next(sixFinished = false) shouldBe 6L
        next(sixFinished = true) shouldBe 7L
    }

    private fun episode(number: Int) = EntryChapter.create()
        .copy(id = number.toLong(), entryId = 1L, chapterNumber = number.toDouble(), sourceOrder = 12L - number)

    private fun progress(episode: Int, positionMs: Long, watchedAt: Long, completed: Boolean) = animeProgressState(
        entryId = 1L,
        chapterId = episode.toLong(),
        resourceKey = "/$episode",
        positionMs = positionMs,
        durationMs = 100_000L,
        completed = completed,
        locatorUpdatedAt = watchedAt,
        completionUpdatedAt = watchedAt,
    )
}
