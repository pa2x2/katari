package eu.kanade.presentation.history

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.history.model.HistoryItem
import tachiyomi.domain.history.model.HistoryWithRelations
import java.util.Date
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.toJavaInstant

class HistoryViewModelStateProvider : PreviewParameterProvider<HistoryViewModel.State> {

    private val multiPage = HistoryViewModel.State(
        searchQuery = null,
        list = listOf(
            HistoryDayExamples.day(rows = 3),
            HistoryDayExamples.day(rows = 1) { it.minus(1.days) },
            HistoryDayExamples.day(rows = 7) { it.minus(2.days) },
        ),
        dialog = null,
    )

    private val shortRecent = HistoryViewModel.State(
        searchQuery = null,
        list = listOf(
            HistoryDayExamples.day(rows = 1),
        ),
        dialog = null,
    )

    private val shortFuture = HistoryViewModel.State(
        searchQuery = null,
        list = listOf(
            HistoryDayExamples.day(rows = 1) { it.plus(1.days) },
        ),
        dialog = null,
    )

    private val empty = HistoryViewModel.State(
        searchQuery = null,
        list = listOf(),
        dialog = null,
    )

    private val loadingWithSearchQuery = HistoryViewModel.State(
        searchQuery = "Example Search Query",
    )

    private val loading = HistoryViewModel.State(
        searchQuery = null,
        list = null,
        dialog = null,
    )

    override val values: Sequence<HistoryViewModel.State> = sequenceOf(
        multiPage,
        shortRecent,
        shortFuture,
        empty,
        loadingWithSearchQuery,
        loading,
    )

    private object HistoryDayExamples {
        fun day(rows: Int, at: (Instant) -> Instant = { it }) = HistoryDay(
            date = at(Clock.System.now()).toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date,
            items = List(rows) { index -> randItem { it.copy(visibleTitle = "Example Title ${index + 1}") } },
        )

        fun randItem(historyBuilder: (HistoryUiItem) -> HistoryUiItem = { it }): HistoryUiItem {
            val isManga = Random.nextBoolean()
            val historyItem = if (isManga) {
                HistoryItem.EntryHistory(
                    HistoryWithRelations(
                        id = Random.nextLong(),
                        chapterId = Random.nextLong(),
                        entryId = Random.nextLong(),
                        entryType = EntryType.MANGA,
                        title = "Test Manga",
                        chapterName = "Chapter 1",
                        chapterNumber = Random.nextDouble(),
                        readAt = Date.from(Clock.System.now().toJavaInstant()),
                        readDuration = Random.nextLong(),
                        isSingleTitle = false,
                        coverData = randomCover(),
                    ),
                )
            } else {
                HistoryItem.EntryHistory(
                    HistoryWithRelations(
                        id = Random.nextLong(),
                        chapterId = Random.nextLong(),
                        entryId = Random.nextLong(),
                        entryType = EntryType.ANIME,
                        title = "Test Anime",
                        chapterName = "Episode 1",
                        chapterNumber = Random.nextDouble(),
                        readAt = Date.from(Clock.System.now().toJavaInstant()),
                        readDuration = Random.nextLong(),
                        isSingleTitle = false,
                        coverData = randomCover(),
                    ),
                )
            }
            val uiItem = HistoryUiItem(
                historyItem = historyItem,
                visibleEntryId = historyItem.entryId,
                visibleTitle = historyItem.entryTitle,
                memberTitle = null,
                visibleCoverData = historyItem.coverData,
            )
            return historyBuilder(uiItem)
        }

        private fun randomCover() = EntryCover(
            entryId = Random.nextLong(),
            sourceId = Random.nextLong(),
            isFavorite = Random.nextBoolean(),
            url = "https://example.com/cover.png",
            lastModified = Random.nextLong(),
        )
    }
}
