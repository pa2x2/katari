package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.runtime.combinedLatestUnit
import app.katari.entry.interactions.runtime.requireProcessor
import app.katari.entry.interactions.translation.EntryTranslationLanguageChoices
import app.katari.translation.api.engine.TranslationEngineId
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Stored translations across the entry types that provide them. */
interface EntryTranslateInteraction {
    val types: Set<EntryType>

    /** Emits when stored translations of any type were written or deleted. */
    val changes: Flow<Unit>

    suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        languages: EntryTranslationLanguageChoices,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation

    suspend fun translatedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    suspend fun translate(
        entry: Entry,
        chapter: EntryChapter,
        setup: EntryTranslateSetup,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult

    suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>)

    suspend fun deleteTranslation(entry: Entry, chapters: List<EntryChapter>)
}

internal class EntryTranslateInteractionDispatch(
    private val processors: Map<EntryType, EntryTranslateProcessor>,
) : EntryTranslateInteraction {
    override val types: Set<EntryType> = processors.keys

    override val changes: Flow<Unit> = processors.values.map { it.changes }.combinedLatestUnit()

    override suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        languages: EntryTranslationLanguageChoices,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation =
        processors.requireProcessor("prepare translation", entry.type)
            .prepare(entry, chapterLanguage, languages, engine)

    override suspend fun translatedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> =
        processors[entry.type]?.translatedChapters(entry, chapters).orEmpty()

    override suspend fun translate(
        entry: Entry,
        chapter: EntryChapter,
        setup: EntryTranslateSetup,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult =
        processors.requireProcessor("translate", entry.type).translate(entry, chapter, setup, onProgress)

    override suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>) {
        processors[entry.type]?.discardUnfinished(entry, chapters)
    }

    override suspend fun deleteTranslation(entry: Entry, chapters: List<EntryChapter>) {
        processors[entry.type]?.deleteTranslation(entry, chapters)
    }
}
