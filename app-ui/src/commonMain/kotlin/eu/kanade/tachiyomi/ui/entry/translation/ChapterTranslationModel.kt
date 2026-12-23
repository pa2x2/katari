package eu.kanade.tachiyomi.ui.entry.translation

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.translation.ui.setup.EntryTranslateGroup
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.translation.ui.setup.EntryTranslateSetupPurpose
import app.katari.translation.api.engine.TranslationEngineId
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkQueueing
import kotlinx.coroutines.launch
import tachiyomi.i18n.*

/** Queueing of a screen's chapters for translation, once [setup] has settled what it needs. */
class ChapterTranslationModel(
    private val host: ChapterWorkHost,
    private val feature: EntryTranslateFeature,
    private val setup: EntryTranslateSetupController,
) : ChapterWorkQueueing {
    private val scope = host.scope

    @Composable
    override fun Overlay() = setup.Overlay()

    override fun queue(items: List<ChapterWorkItem>) {
        if (items.isEmpty()) return
        scope.launch {
            val groups = items.groupBy { EntryTranslateGroup(it.entry, it.chapter.language) }
            val ready = setup.settle(groups.keys, EntryTranslateSetupPurpose.Translate) ?: return@launch
            // An engine chosen meanwhile leaves the groups as they are, as none has one of its own
            groups.forEach { (group, groupItems) ->
                val chapters = groupItems.map { it.chapter }
                feature.translate(group.entry, chapters, ready.getValue(group).setup, startNow = false)
            }
            host.queued(items, feature, MR.plurals.chapter_translation_queued)
        }
    }

    override fun retryOnceSetUp(items: List<ChapterWorkItem>, engine: TranslationEngineId) {
        scope.launch {
            if (setup.setUpEngine(engine)) feature.retry(items.map { it.id })
        }
    }
}
