package tachiyomi.domain.updates.model

/**
 * The updates of the feed's window, before the user's feed filters.
 *
 * @param fromHiddenSources the entry of each update left out because its source is turned off, so the feed can say so.
 */
data class UpdatesFeed(
    val rows: List<UpdatesFeedRow>,
    val fromHiddenSources: List<Long>,
)

/**
 * @param categoryIds the categories of the entry and of the entries merged with it; Default when there are none.
 * @param showsChapterPreviews whether the series the update shows under, the one its entry is merged into if any,
 * shows its chapters' stills.
 */
data class UpdatesFeedRow(
    val update: UpdatesWithRelations,
    val categoryIds: Set<Long>,
    val showsChapterPreviews: Boolean,
)
