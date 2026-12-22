package tachiyomi.data.updates

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryCover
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
        scanlator: String?,
        chapterGroupTitle: String?,
        chapterUrl: String,
        chapterPreviewUrl: String?,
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
        excludedScanlator: String?,
        isSingleTitle: Boolean,
    ): UpdatesWithRelations = UpdatesWithRelations(
        entryId = entryId,
        entryType = EntryType.valueOf(entryType.uppercase()),
        entryTitle = entryTitle,
        entryDownloadTitle = entryDownloadTitle,
        chapterId = chapterId,
        chapterName = chapterName,
        scanlator = scanlator,
        chapterGroupTitle = chapterGroupTitle,
        chapterUrl = chapterUrl,
        chapterPreviewUrl = chapterPreviewUrl,
        isSingleTitle = isSingleTitle,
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
        scanlator: String?,
        chapterGroupTitle: String?,
        chapterUrl: String,
        chapterPreviewUrl: String?,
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
        excludedScanlator: String?,
        isSingleTitle: Boolean,
        categoryIds: String,
        visibleChapterFlags: Long,
    ): UpdatesFeedRow = UpdatesFeedRow(
        update = mapUpdatesWithRelations(
            profileId, entryId, entryType, entryTitle, entryDownloadTitle, chapterId, chapterName, scanlator,
            chapterGroupTitle, chapterUrl, chapterPreviewUrl, read, bookmark, started, progressPosition, source,
            favorite, thumbnailUrl, coverLastModified, dateUpload, dateFetch, excludedScanlator, isSingleTitle,
        ),
        categoryIds = categoryIds
            .takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapTo(mutableSetOf()) { it.toLong() }
            ?: setOf(Category.UNCATEGORIZED_ID),
        showsChapterPreviews = Entry.showsChapterPreviews(visibleChapterFlags),
    )
}
