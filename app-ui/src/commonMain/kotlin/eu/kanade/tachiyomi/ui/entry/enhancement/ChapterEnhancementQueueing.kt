package eu.kanade.tachiyomi.ui.entry.enhancement

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.enhance.EntryEnhanceFeature
import app.katari.entry.interactions.enhance.EntryEnhancePreparation
import app.katari.translation.api.engine.TranslationEngineId
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkQueueing
import kotlinx.coroutines.launch
import tachiyomi.i18n.*

/**
 * Queueing of a screen's chapters for enhancement with their series' upscaling. Nothing is asked first: the upscaling
 * is chosen per series in the reader, so chapters it can't run for are left out and the user is told where to fix it.
 */
class ChapterEnhancementQueueing(
    private val host: ChapterWorkHost,
    private val feature: EntryEnhanceFeature,
) : ChapterWorkQueueing {
    override fun queue(items: List<ChapterWorkItem>) {
        if (items.isEmpty()) return
        host.scope.launch {
            val preparations = items.map { it.entry }.distinctBy { it.id }.associate { it.id to feature.prepare(it) }
            val ready = items.filter { preparations[it.entry.id] is EntryEnhancePreparation.Ready }
            when {
                ready.isNotEmpty() -> {
                    ready.groupBy { it.entry }.forEach { (entry, group) ->
                        feature.enqueueWithCurrentSettings(entry, group.map { it.chapter })
                    }
                    host.queued(ready, feature, MR.plurals.chapter_enhancement_queued)
                }
                preparations.values.any { it == EntryEnhancePreparation.NeedsSetup } ->
                    host.showMessage(MR.strings.chapter_enhancement_setup_required)
                else -> host.showMessage(MR.strings.chapter_enhancement_upscaling_off)
            }
        }
    }

    // Nothing it does goes through a translation engine
    override fun retryOnceSetUp(items: List<ChapterWorkItem>, engine: TranslationEngineId) = Unit

    @Composable
    override fun Overlay() = Unit
}
