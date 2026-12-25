package tachiyomi.domain.history.model

/** @param fromHiddenSources the entry of each record left out because its source is turned off, so History can say so. */
data class HistoryFeed(
    val rows: List<HistoryWithRelations>,
    val fromHiddenSources: List<Long>,
)
