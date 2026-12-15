package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.runtime.combinedLatestUnit
import app.katari.entry.interactions.runtime.requireProcessor
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Enhanced pages across the entry types that provide them. */
interface EntryEnhanceInteraction {
    val types: Set<EntryType>

    /** Emits when enhanced pages of any type were written or deleted. */
    val changes: Flow<Unit>

    suspend fun prepare(entry: Entry): EntryEnhancePreparation

    /** Whether [entry]'s upscaling is on, which enhancing its chapters needs; false for a type with no enhancement. */
    fun upscalingOn(entry: Entry): Flow<Boolean>

    suspend fun enhancedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    suspend fun enhance(
        entry: Entry,
        chapter: EntryChapter,
        preset: ImageEnhancementPresetId,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult

    suspend fun deleteEnhancement(entry: Entry, chapters: List<EntryChapter>)
}

internal class EntryEnhanceInteractionDispatch(
    private val processors: Map<EntryType, EntryEnhanceProcessor>,
) : EntryEnhanceInteraction {
    override val types: Set<EntryType> = processors.keys

    override val changes: Flow<Unit> = processors.values.map { it.changes }.combinedLatestUnit()

    override suspend fun prepare(entry: Entry): EntryEnhancePreparation =
        processors.requireProcessor("prepare enhancement", entry.type).prepare(entry)

    override fun upscalingOn(entry: Entry): Flow<Boolean> = processors[entry.type]?.upscalingOn(entry) ?: flowOf(false)

    override suspend fun enhancedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> =
        processors[entry.type]?.enhancedChapters(entry, chapters).orEmpty()

    override suspend fun enhance(
        entry: Entry,
        chapter: EntryChapter,
        preset: ImageEnhancementPresetId,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult =
        processors.requireProcessor("enhance", entry.type).enhance(entry, chapter, preset, onProgress)

    override suspend fun deleteEnhancement(entry: Entry, chapters: List<EntryChapter>) {
        processors[entry.type]?.deleteEnhancement(entry, chapters)
    }
}
