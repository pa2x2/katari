package tachiyomi.domain.history.model

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.chapterNumberLabel
import java.util.Date

data class HistoryWithRelations(
    val id: Long,
    val chapterId: Long,
    val entryId: Long,
    val entryType: EntryType,
    val title: String,
    val chapterName: String,
    val chapterNumber: Double,
    /** See [tachiyomi.domain.entry.model.EntryChapter.numberText]. */
    val chapterNumberText: String? = null,
    /** See [tachiyomi.domain.entry.model.EntryChapter.language]. */
    val chapterLanguage: String? = null,
    /** The heading of the group the chapter belongs to, such as a volume; null when it belongs to none. */
    val chapterGroupTitle: ChapterGroupTitle? = null,
    val readAt: Date?,
    val readDuration: Long,
    /** Whether the entry is always one chapter, whose [chapterName] then says nothing. */
    val isSingleTitle: Boolean,
    val coverData: EntryCover,
) {
    val chapterNumberLabel: String?
        get() = chapterNumberLabel(chapterNumber, chapterNumberText)
}
