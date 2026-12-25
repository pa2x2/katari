package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.translation.api.engine.TranslationEngineId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Translates downloaded chapters in the background and keeps the results with their downloads, so a chapter opened
 * later shows them straight away.
 */
interface EntryTranslateFeature : EntryChapterWorkFeature {
    /**
     * Resolves what [entry]'s chapters that state [chapterLanguage] would be translated with from its languages and the
     * profile's settings, and what the user must resolve first. [engine] takes the place of the profile's.
     * `null` when the feature does not apply to [entry].
     */
    suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        engine: TranslationEngineId? = null,
    ): EntryTranslatePreparation?

    /**
     * Queues [chapters] to be translated with [setup]. Chapters not downloaded yet wait for their download, which must
     * already be queued; when [startNow] is set they go ahead of the rest of the queue.
     */
    suspend fun translate(entry: Entry, chapters: List<EntryChapter>, setup: EntryTranslateSetup, startNow: Boolean)

    companion object {
        val KIND = EntryChapterWorkKind("translation")
    }
}
