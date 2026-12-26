package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.DefaultEntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.translate.queue.EntryTranslateSetupCodec
import app.katari.translation.api.engine.TranslationEngineId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal class DefaultEntryTranslateFeature(
    private val work: DefaultEntryChapterWorkFeature,
    private val handler: EntryTranslateWorkHandler,
) : EntryTranslateFeature, EntryChapterWorkFeature by work {
    override suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation? =
        if (isApplicable(entry.type, entry.source)) handler.prepare(entry, chapterLanguage, engine) else null

    override suspend fun translate(
        entry: Entry,
        chapters: List<EntryChapter>,
        setup: EntryTranslateSetup,
        startNow: Boolean,
    ) {
        work.enqueue(entry, chapters, EntryTranslateSetupCodec.encode(setup), startNow)
    }
}
