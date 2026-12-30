package app.katari.entry.interactions.manga.translation.background

import app.katari.entry.interactions.manga.reader.image.source.openStillImage
import app.katari.entry.interactions.manga.reader.text.image.MangaDisplayedPageImage
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslation
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationSetup
import app.katari.entry.interactions.manga.translation.artifact.MangaTranslatedPage
import app.katari.entry.interactions.manga.translation.artifact.MangaTranslatedRegion
import app.katari.entry.interactions.manga.translation.context.mangaPageContext
import app.katari.entry.interactions.manga.translation.pages.MangaDownloadedPage
import app.katari.model.image.ImageContentKey
import app.katari.text.recognition.api.TextRecognitionFeature
import app.katari.text.recognition.api.preparation.TextRecognitionPreparation
import app.katari.text.recognition.api.preparation.TextRecognitionSetupPreparation
import app.katari.text.recognition.api.request.TextRecognitionPriority
import app.katari.text.recognition.api.request.TextRecognitionRequest
import app.katari.text.recognition.api.request.TextRecognitionSetupRequest
import app.katari.text.recognition.api.result.TextRecognitionExecution
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.engine.TranslationEngineSelection
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationRequirement
import app.katari.translation.api.preparation.TranslationRoutePreparation
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.api.request.TranslationBatch
import app.katari.translation.api.request.TranslationContext
import app.katari.translation.api.request.TranslationRouteRequest
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import app.katari.translation.api.request.TranslationWorkContext
import app.katari.translation.api.result.TranslationBatchUpdate
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Recognizes and translates the raw pages of a chapter with exactly the given setup, without asking anyone.
 *
 * The texts of a page are translated together, in light of the series and of the page before. A page that cannot be
 * decoded or recognized is left out, and a text that cannot be translated is kept without a translation; the reader
 * fills both in live. Anything that needs the user, such as a deleted model, stops the whole chapter instead, and so
 * does an engine that fails: its translations would be missing from every page that follows. The pages done until then
 * are worth keeping, and are given back as `kept` to go on from.
 */
internal class MangaChapterTranslator(
    private val recognition: TextRecognitionFeature,
    private val translation: TranslationFeature,
) {
    suspend fun translate(
        pages: List<MangaDownloadedPage>,
        setup: MangaChapterTranslationSetup,
        work: TranslationWorkContext?,
        kept: List<MangaTranslatedPage>,
        onPageDone: (done: Int, translated: List<MangaTranslatedPage>) -> Unit,
    ): MangaChapterTranslationOutcome {
        whatStops(setup)?.let { return it }
        val keptByFile = kept.associateBy(MangaTranslatedPage::fileName)
        val translated = mutableListOf<MangaTranslatedPage>()
        var lastSkip: String? = null
        var textBefore = emptyList<String>()
        pages.forEachIndexed { index, page ->
            when (
                val outcome = translatePage(
                    page,
                    keptByFile[page.fileName],
                    setup,
                    mangaPageContext(work, textBefore),
                )
            ) {
                is PageOutcome.Translated -> {
                    translated += outcome.page
                    textBefore = outcome.page.regions.map { it.region.text }
                }
                is PageOutcome.Skipped -> {
                    logcat(LogPriority.WARN) { "Page ${page.fileName} left for the reader: ${outcome.reason}" }
                    lastSkip = outcome.reason
                    textBefore = emptyList()
                }
                is PageOutcome.Stopped -> return outcome.outcome
            }
            onPageDone(index + 1, translated.toList())
        }
        if (translated.isEmpty()) {
            logcat(LogPriority.WARN) { "No page of ${pages.size} could be recognized" }
            return MangaChapterTranslationOutcome.NothingRecognized(lastSkip)
        }
        return MangaChapterTranslationOutcome.Translated(MangaChapterTranslation(setup, translated))
    }

    /** Why [setup] can't translate now, or `null` when it can. */
    private suspend fun whatStops(setup: MangaChapterTranslationSetup): MangaChapterTranslationOutcome? {
        val recognitionSetup = recognition.prepare(TextRecognitionSetupRequest(setup.pageLanguage, setup.pipeline))
        if (recognitionSetup !is TextRecognitionSetupPreparation.Ready) {
            return MangaChapterTranslationOutcome.SetupRequired
        }
        val route = translation.prepareRoute(
            TranslationRouteRequest(
                sourceLanguage = setup.route.sourceLanguage,
                targetLanguage = TranslationTargetLanguageSelection.Explicit(setup.route.targetLanguage),
                engine = TranslationEngineSelection.Explicit(setup.route.engine),
            ),
        )
        return when (route) {
            is TranslationRoutePreparation.Ready ->
                MangaChapterTranslationOutcome.SetupRequired.takeUnless { route.presentation.answersInline() }
            is TranslationRequirement -> route.outcome()
        }
    }

    private fun TranslationRequirement.outcome(): MangaChapterTranslationOutcome {
        val reason = (this as? TranslationPreparation.Unavailable)?.reason
        return if (reason is TranslationUnavailableReason.EngineUnavailable) {
            MangaChapterTranslationOutcome.EngineFailed(reason.failure)
        } else {
            MangaChapterTranslationOutcome.SetupRequired
        }
    }

    private suspend fun translatePage(
        page: MangaDownloadedPage,
        kept: MangaTranslatedPage?,
        setup: MangaChapterTranslationSetup,
        context: TranslationContext,
    ): PageOutcome {
        val bytes = page.read()
        // Its file may have been replaced since
        if (kept != null && kept.content == ImageContentKey.sha256(bytes.inputStream())) {
            return PageOutcome.Translated(kept)
        }
        // The native decoder can throw on a page it can't read, rather than turn it down
        val image = try {
            openStillImage(bytes, displayProfile = null, opening = null)
                ?.use { MangaDisplayedPageImage.share(it, cropBorders = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e) { "Page ${page.fileName} can't be decoded" }
            return PageOutcome.Skipped(reason = null)
        }
        if (image == null) {
            logcat(LogPriority.WARN) { "Page ${page.fileName} is in a format that can't be read" }
            return PageOutcome.Skipped(reason = null)
        }
        val result = image.use {
            val request = TextRecognitionRequest(
                image = image,
                language = setup.pageLanguage,
                pipeline = setup.pipeline,
                priority = TextRecognitionPriority.Background,
            )
            val ready = recognition.prepare(request) as? TextRecognitionPreparation.Ready
                ?: return PageOutcome.Stopped(MangaChapterTranslationOutcome.SetupRequired)
            when (val execution = recognition.recognize(ready.recognition)) {
                is TextRecognitionExecution.Success -> execution.result
                is TextRecognitionExecution.PreparationChanged ->
                    return PageOutcome.Stopped(MangaChapterTranslationOutcome.SetupRequired)
                is TextRecognitionExecution.Failed -> return PageOutcome.Skipped(execution.message)
            }
        }
        val translations = arrayOfNulls<String>(result.regions.size)
        var stopped: MangaChapterTranslationOutcome? = null
        translation.translateBatch(TranslationBatch(setup.route, result.regions.map { it.text }, context))
            .collect { update ->
                when (update) {
                    is TranslationBatchUpdate.Translated -> translations[update.index] = update.text
                    is TranslationBatchUpdate.Failed -> Unit
                    is TranslationBatchUpdate.EngineFailed ->
                        stopped = MangaChapterTranslationOutcome.EngineFailed(update.failure)
                    is TranslationBatchUpdate.Blocked -> stopped = update.requirement.outcome()
                }
            }
        stopped?.let { return PageOutcome.Stopped(it) }
        val regions = result.regions.mapIndexed { index, region -> MangaTranslatedRegion(region, translations[index]) }
        return PageOutcome.Translated(MangaTranslatedPage(page.fileName, image.rawContent, image.size, regions))
    }

    private sealed interface PageOutcome {
        data class Translated(val page: MangaTranslatedPage) : PageOutcome

        /** [reason] is what recognition reported, which the queue shows; null when only the log says why. */
        data class Skipped(val reason: String?) : PageOutcome

        /** The whole chapter stops here, with [outcome]. */
        data class Stopped(val outcome: MangaChapterTranslationOutcome) : PageOutcome
    }
}

internal sealed interface MangaChapterTranslationOutcome {
    data class Translated(val translation: MangaChapterTranslation) : MangaChapterTranslationOutcome

    /** The setup needs something from the user, such as a model download or a disclosure. */
    data object SetupRequired : MangaChapterTranslationOutcome

    /** No page could be recognized; [reason] is why the last one could not. */
    data class NothingRecognized(val reason: String?) : MangaChapterTranslationOutcome

    data class EngineFailed(val failure: TranslationEngineFailure) : MangaChapterTranslationOutcome
}
