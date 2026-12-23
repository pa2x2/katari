package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.chapterwork.EntryChapterWorkSetup
import app.katari.entry.interactions.translate.queue.EntryTranslateSetupCodec
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationUnavailableReason
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Translation as a kind of background chapter work: chapters are translated with their series' languages. */
internal class EntryTranslateWorkHandler(
    private val translate: EntryTranslateInteraction,
    private val languages: EntryTranslationLanguagesFeature,
    override val preferences: EntryTranslatePreferences,
    private val usesNetwork: (TranslationEngineId) -> Boolean,
) : EntryChapterWorkHandler {
    override val kind: EntryChapterWorkKind = EntryTranslateFeature.KIND

    override val types: Set<EntryType>
        get() = translate.types

    override val changes: Flow<Unit>
        get() = translate.changes

    suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation =
        translate.prepare(entry, chapterLanguage, languages.observe(entry).first(), engine)

    override suspend fun currentSetup(entry: Entry, chapterLanguage: String?): EntryChapterWorkSetup =
        when (val preparation = prepare(entry, chapterLanguage, engine = null)) {
            is EntryTranslatePreparation.Ready -> EntryChapterWorkSetup.Ready(
                EntryTranslateSetupCodec.encode(preparation.setup),
            )
            is EntryTranslatePreparation.Blocked -> EntryChapterWorkSetup.NeedsUser(
                preparation.engineFailure()?.let {
                    EntryChapterWorkFailure.TranslationEngineFailed(it, progress = null)
                }
                    ?: EntryChapterWorkFailure.SetupRequired,
            )
        }

    override fun turnedOff(entry: Entry): Flow<Boolean> = flowOf(false)

    override suspend fun usesNetwork(setup: String): Boolean =
        EntryTranslateSetupCodec.decode(setup)?.engine?.let(usesNetwork) == true

    override suspend fun doneChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> =
        translate.translatedChapters(entry, chapters)

    override suspend fun process(
        entry: Entry,
        chapter: EntryChapter,
        setup: String,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult {
        val decoded = EntryTranslateSetupCodec.decode(setup)
        if (decoded == null) {
            // Retrying prepares the chapter again with the current settings.
            logcat(LogPriority.WARN) { "Queued setup of chapter ${chapter.id} cannot be read: $setup" }
            return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.SetupRequired)
        }
        return translate.translate(entry, chapter, decoded, onProgress)
    }

    override suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>) {
        translate.discardUnfinished(entry, chapters)
    }

    override suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>) {
        translate.deleteTranslation(entry, chapters)
    }
}

/** The engine's own reason, where it is all that is in the way. */
private fun EntryTranslatePreparation.Blocked.engineFailure(): TranslationEngineFailure? {
    val translation = requirements.singleOrNull() as? EntryTranslateRequirement.Translation
    val unavailable = translation?.requirement as? TranslationPreparation.Unavailable
    return (unavailable?.reason as? TranslationUnavailableReason.EngineUnavailable)?.failure
}
