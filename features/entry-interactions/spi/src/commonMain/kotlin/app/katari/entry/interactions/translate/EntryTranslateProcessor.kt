package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.translation.EntryTranslationLanguageChoices
import app.katari.translation.api.engine.TranslationEngineId
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Makes and keeps stored translations of one entry type's downloaded chapters. */
interface EntryTranslateProcessor {
    /** Emits when stored translations were written or deleted. */
    val changes: Flow<Unit>

    /**
     * What [entry]'s chapters that state [chapterLanguage] would be translated with, given the series' chosen
     * [languages] and [engine], null for the profile's, and what blocks it.
     */
    suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        languages: EntryTranslationLanguageChoices,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation

    /** Those of [chapters] that have a stored translation. */
    suspend fun translatedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    /**
     * Translates the downloaded [chapter] with [setup] and stores the result, reporting progress as it goes. Nothing is
     * stored unless it succeeds; cancellation stores nothing either.
     */
    suspend fun translate(
        entry: Entry,
        chapter: EntryChapter,
        setup: EntryTranslateSetup,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult

    suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>)

    suspend fun deleteTranslation(entry: Entry, chapters: List<EntryChapter>)
}
