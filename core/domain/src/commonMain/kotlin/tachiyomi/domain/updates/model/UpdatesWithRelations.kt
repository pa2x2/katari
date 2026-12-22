package tachiyomi.domain.updates.model

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.EntryCover

data class UpdatesWithRelations(
    val entryId: Long,
    val entryType: EntryType,
    val entryTitle: String,
    /** The name the entry's downloads are stored under, which differs from [entryTitle] for a merged entry's member. */
    val entryDownloadTitle: String,
    val chapterId: Long,
    val chapterName: String,
    val scanlator: String?,
    /** The language the chapter is in; null when its source doesn't say. */
    val chapterLanguage: String? = null,
    /** The heading of the group the chapter belongs to, such as a volume; null when it belongs to none. */
    val chapterGroupTitle: ChapterGroupTitle? = null,
    val chapterUrl: String,
    /** The chapter's still from its source, such as an episode's frame; null when the source gave none. */
    val chapterPreviewUrl: String?,
    /** The still's width divided by its height; null when its source didn't say. */
    val chapterPreviewAspectRatio: Float?,
    /** Whether the entry is always one chapter, whose [chapterName] then says nothing. */
    val isSingleTitle: Boolean,
    val read: Boolean,
    val bookmark: Boolean,
    val started: Boolean,
    val progressPosition: Long,
    val sourceId: Long,
    val dateFetch: Long,
    val coverData: EntryCover,
    val dateUpload: Long = 0,
)
