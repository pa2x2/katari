package app.katari.entry.interactions.manga.translation.background

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslation
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationSetup
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationStore
import app.katari.entry.interactions.manga.translation.context.mangaWorkContext
import app.katari.entry.interactions.manga.translation.pages.MangaDownloadedChapterPages
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translate.EntryTranslateProcessor
import app.katari.entry.interactions.translate.EntryTranslateSetup
import app.katari.entry.interactions.translation.EntryTranslationLanguageChoices
import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.request.ResolvedTranslationRoute
import eu.kanade.domain.source.language.contentLanguage
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized
import java.io.IOException

/** Translates downloaded manga chapters into stored translations the reader opens with. */
internal class MangaEntryTranslateProcessor(
    private val sourceManager: SourceManager,
    private val store: () -> MangaChapterTranslationStore,
    private val pages: () -> MangaDownloadedChapterPages,
    private val translator: () -> MangaChapterTranslator,
    private val preparer: () -> MangaChapterTranslationPreparer,
) : EntryTranslateProcessor {

    override val changes: Flow<Unit> = flow { emitAll(store().changes) }

    override suspend fun prepare(
        entry: Entry,
        chapterLanguage: String?,
        languages: EntryTranslationLanguageChoices,
        engine: TranslationEngineId?,
    ): EntryTranslatePreparation {
        val source = sourceManager.get(entry.source) as? EntryCatalogueSource
        val declared = contentLanguage(entry, chapterLanguage, source?.lang)
        return preparer().prepare(
            pageLanguage = languages.contentLanguage ?: declared?.let(LanguageTag::parse),
            targetLanguage = languages.targetLanguage,
            engine = engine,
        )
    }

    override suspend fun translatedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        val source = sourceManager.get(entry.source) ?: return emptySet()
        return store().translatedChapters(chapters, entry, source)
    }

    override suspend fun translate(
        entry: Entry,
        chapter: EntryChapter,
        setup: EntryTranslateSetup,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult {
        val chapterSetup = setup.toChapterSetup()
            ?: return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.SetupRequired)
        // The queue resumes in the background, possibly as the process starts and before the sources have loaded
        sourceManager.awaitInitialized()
        val source = sourceManager.get(entry.source)
            ?: return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.DownloadMissing)
        val kept = store().readUnfinished(chapter, entry, source)?.takeIf { it.setup == chapterSetup }?.pages.orEmpty()
        var translated = kept
        var progress = EntryChapterWorkProgress(0, 0)
        var outcome: MangaChapterTranslationOutcome? = null
        try {
            outcome = pages().use(chapter, entry, source) { chapterPages ->
                progress = progress.copy(total = chapterPages.size)
                onProgress(progress)
                translator().translate(
                    pages = chapterPages,
                    setup = chapterSetup,
                    work = mangaWorkContext(entry.title, entry.description),
                    kept = kept,
                ) { done, pages ->
                    if (pages.size > translated.size) translated = pages
                    progress = progress.copy(done = done)
                    onProgress(progress)
                }
            } ?: return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.DownloadMissing)
        } finally {
            if (outcome !is MangaChapterTranslationOutcome.Translated && translated.size > kept.size) {
                // Pausing or losing the network cancels this work, and its pages are kept all the same
                withContext(NonCancellable) {
                    keepUnfinished(chapter, entry, source, MangaChapterTranslation(chapterSetup, translated))
                }
            }
        }
        return when (outcome) {
            is MangaChapterTranslationOutcome.Translated -> {
                val _ = store().write(chapter, entry, source, outcome.translation)
                EntryChapterWorkResult.Done
            }
            MangaChapterTranslationOutcome.SetupRequired ->
                EntryChapterWorkResult.Failed(EntryChapterWorkFailure.SetupRequired)
            is MangaChapterTranslationOutcome.NothingRecognized ->
                EntryChapterWorkResult.Failed(EntryChapterWorkFailure.Error(outcome.reason))
            is MangaChapterTranslationOutcome.EngineFailed -> EntryChapterWorkResult.Failed(
                EntryChapterWorkFailure.TranslationEngineFailed(outcome.failure, progress.takeIf { it.done > 0 }),
            )
        }
    }

    private suspend fun keepUnfinished(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
        translation: MangaChapterTranslation,
    ) = try {
        store().writeUnfinished(chapter, entry, source, translation)
    } catch (error: IOException) {
        logcat(LogPriority.WARN, error) { "Translated pages of chapter ${chapter.id} not kept" }
    }

    override suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>) {
        val source = sourceManager.get(entry.source) ?: return
        store().deleteUnfinished(chapters, entry, source)
    }

    override suspend fun deleteTranslation(entry: Entry, chapters: List<EntryChapter>) {
        val source = sourceManager.get(entry.source) ?: return
        chapters.forEach { store().delete(it, entry, source) }
    }

    /** The setup as stored with the translation; `null` when it names no recognition pipeline. */
    private fun EntryTranslateSetup.toChapterSetup(): MangaChapterTranslationSetup? = MangaChapterTranslationSetup(
        pageLanguage = contentLanguage,
        pipeline = recognition ?: return null,
        route = ResolvedTranslationRoute(contentLanguage, targetLanguage, engine),
    )
}
