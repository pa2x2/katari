package tachiyomi.domain.history.model

/** @param fromHiddenSources records left out because their source is turned off, counted so History can say so. */
data class HistoryFeed(
    val rows: List<HistoryWithRelations>,
    val fromHiddenSources: Int,
)
