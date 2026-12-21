package tachiyomi.data.updates

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.joinedScanlators
import tachiyomi.domain.updates.model.UpdatesFeedRow
import tachiyomi.domain.updates.model.UpdatesWithRelations

object UpdatesMapper {
    @Suppress("UNUSED_PARAMETER")
    fun mapUpdatesWithRelations(
        profileId: Long,
        entryId: Long,
        entryType: String,
        entryTitle: String,
        entryDownloadTitle: String,
        chapterId: Long,
        chapterName: String,
        scanlators: List<String>,
        chapterGroupTitle: String?,
        chapterUrl: String,
        read: Boolean,
        bookmark: Boolean,
        started: Long,
        progressPosition: Long,
        source: Long,
        favorite: Boolean,
        thumbnailUrl: String?,
        coverLastModified: Long,
        dateUpload: Long,
        dateFetch: Long,
    ): UpdatesWithRelations = UpdatesWithRelations(
        entryId = entryId,
        entryType = EntryType.valueOf(entryType.uppercase()),
        entryTitle = entryTitle,
        entryDownloadTitle = entryDownloadTitle,
        chapterId = chapterId,
        chapterName = chapterName,
        scanlator = scanlators.joinedScanlators(),
        chapterGroupTitle = chapterGroupTitle,
        chapterUrl = chapterUrl,
        read = read,
        bookmark = bookmark,
        started = started != 0L,
        progressPosition = progressPosition,
        sourceId = source,
        dateFetch = dateFetch,
        coverData = EntryCover(
            entryId = entryId,
            sourceId = source,
            isFavorite = favorite,
            url = thumbnailUrl,
            lastModified = coverLastModified,
        ),
        dateUpload = dateUpload,
    )

    fun mapFeedRow(
        profileId: Long,
        entryId: Long,
        entryType: String,
        entryTitle: String,
        entryDownloadTitle: String,
        chapterId: Long,
        chapterName: String,
        scanlators: List<String>,
        chapterGroupTitle: String?,
        chapterUrl: String,
        read: Boolean,
        bookmark: Boolean,
        started: Long,
        progressPosition: Long,
        source: Long,
        favorite: Boolean,
        thumbnailUrl: String?,
        coverLastModified: Long,
        dateUpload: Long,
        dateFetch: Long,
        categoryIds: String,
    ): UpdatesFeedRow = UpdatesFeedRow(
        update = mapUpdatesWithRelations(
            profileId, entryId, entryType, entryTitle, entryDownloadTitle, chapterId, chapterName, scanlators,
            chapterGroupTitle, chapterUrl, read, bookmark, started, progressPosition, source, favorite, thumbnailUrl,
            coverLastModified, dateUpload, dateFetch,
        ),
        categoryIds = categoryIds
            .takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapTo(mutableSetOf()) { it.toLong() }
            ?: setOf(Category.UNCATEGORIZED_ID),
    )
}
