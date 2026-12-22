package tachiyomi.data.updates

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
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
        chapterLanguage: String?,
        chapterGroupKey: String?,
        chapterGroupTitle: String?,
        chapterUrl: String,
        chapterPreviewUrl: String?,
        chapterPreviewAspectRatio: Float?,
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
        isSingleTitle: Boolean,
    ): UpdatesWithRelations = UpdatesWithRelations(
        entryId = entryId,
        entryType = EntryType.valueOf(entryType.uppercase()),
        entryTitle = entryTitle,
        entryDownloadTitle = entryDownloadTitle,
        chapterId = chapterId,
        chapterName = chapterName,
        scanlator = scanlators.joinedScanlators(),
        chapterLanguage = chapterLanguage,
        chapterGroupTitle = ChapterGroupTitle.ofNullable(chapterGroupKey, chapterGroupTitle),
        chapterUrl = chapterUrl,
        chapterPreviewUrl = chapterPreviewUrl,
        chapterPreviewAspectRatio = chapterPreviewAspectRatio,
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
        scanlators: List<String>,
        chapterLanguage: String?,
        chapterGroupKey: String?,
        chapterGroupTitle: String?,
        chapterUrl: String,
        chapterPreviewUrl: String?,
        chapterPreviewAspectRatio: Float?,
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
        isSingleTitle: Boolean,
        categoryIds: String,
        visibleChapterFlags: Long,
    ): UpdatesFeedRow = UpdatesFeedRow(
        update = mapUpdatesWithRelations(
            profileId, entryId, entryType, entryTitle, entryDownloadTitle, chapterId, chapterName, scanlators,
            chapterLanguage, chapterGroupKey, chapterGroupTitle, chapterUrl, chapterPreviewUrl,
            chapterPreviewAspectRatio, read, bookmark, started, progressPosition, source, favorite, thumbnailUrl,
            coverLastModified, dateUpload, dateFetch, isSingleTitle,
        ),
        categoryIds = categoryIds
            .takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapTo(mutableSetOf()) { it.toLong() }
            ?: setOf(Category.UNCATEGORIZED_ID),
        showsChapterPreviews = Entry.showsChapterPreviews(visibleChapterFlags),
    )
}
