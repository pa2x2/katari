package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Makes and keeps enhanced pages of one entry type's downloaded chapters. */
interface EntryEnhanceProcessor {
    /** Emits when enhanced pages were written or deleted. */
    val changes: Flow<Unit>

    /** What [entry]'s chapters would be enhanced with now, from the series' upscaling. */
    suspend fun prepare(entry: Entry): EntryEnhancePreparation

    /** Whether [entry]'s upscaling is on, as it changes. */
    fun upscalingOn(entry: Entry): Flow<Boolean>

    /** Those of [chapters] whose pages are all enhanced. */
    suspend fun enhancedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    /**
     * Enhances the pages of the downloaded [chapter] with [preset] and keeps them, reporting progress as it goes. The
     * chapter counts as enhanced only once every page is.
     */
    suspend fun enhance(
        entry: Entry,
        chapter: EntryChapter,
        preset: ImageEnhancementPresetId,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult

    suspend fun deleteEnhancement(entry: Entry, chapters: List<EntryChapter>)
}
