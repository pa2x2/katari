package app.katari.entry.interactions.manga.reader.image.enhancement

import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.preparation.ImageEnhancementRequirement
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.request.ImageEnhancementRequest
import app.katari.image.enhancement.api.result.ImageEnhancementExecution
import app.katari.image.enhancement.api.result.KeptEnhancedImages
import app.katari.image.enhancement.ui.status.ImageEnhancementHold
import app.katari.image.enhancement.ui.status.ImageEnhancementHolds
import app.katari.model.image.ImageSize
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import kotlin.math.ceil

/**
 * Enhances [page] with [preset] and draws it from the result. [displayProfile] is the screen's ICC profile, as pages
 * open with it. [enhancing] lists the pages being enhanced now. [onScreen] tells whether the viewer shows [page] now,
 * which puts it ahead of the pages laid out around it. [kept] is the chapter's pages enhanced ahead, null when it has
 * none. A page held up by something the user has to answer reports it to [holds] and tries again once answered.
 */
internal class PageEnhancer(
    private val feature: ImageEnhancementFeature,
    private val preset: ImageEnhancementPresetId,
    private val displayProfile: ByteArray?,
    private val page: ReaderPage,
    private val enhancing: MutableStateFlow<List<ReaderPage>>,
    private val onScreen: () -> Boolean,
    private val kept: suspend () -> KeptEnhancedImages?,
    private val holds: ImageEnhancementHolds,
) {
    /**
     * Enhances [image], laid out at [fittedScale] screen pixels per image pixel, unless it is shown at or below its own
     * size. Returns once the enhanced page is drawn or enhancement can't run; cancelling stops it between tiles.
     */
    suspend fun enhance(image: PageImage.Still, fittedScale: Float) {
        if (image.version.value.enhanced) return
        while (true) {
            val attempt = holds.attempts.value
            val hold = enhanceOnce(image, fittedScale) ?: return
            holds.report(hold)
            holds.attempts.first { it != attempt }
        }
    }

    /** Enhances [image] once; returns what holds it up until the user answers, or null when nothing does. */
    private suspend fun enhanceOnce(image: PageImage.Still, fittedScale: Float): ImageEnhancementHold? {
        val decoder = image.openFile() ?: return null
        return PageFileImage(decoder, image.fileContent()).use { file ->
            val shown =
                ImageSize(ceil(file.size.width * fittedScale).toInt(), ceil(file.size.height * fittedScale).toInt())
            when (val preparation = feature.prepare(ImageEnhancementRequest(file, preset, shown))) {
                is ImageEnhancementPreparation.Ready -> when (val result = enhance(preparation, kept())) {
                    is ImageEnhancementExecution.Success -> {
                        image.showEnhanced(EnhancedPageSource(result.image, image.bounds, displayProfile))
                        null
                    }
                    is ImageEnhancementExecution.Unreachable -> holds.heldBy(result)
                    is ImageEnhancementExecution.PreparationChanged, is ImageEnhancementExecution.Failed -> {
                        logcat(LogPriority.WARN) { "Page not enhanced with ${preset.value}: $result" }
                        null
                    }
                }
                ImageEnhancementPreparation.NotNeeded -> null
                is ImageEnhancementPreparation.DisclosureRequired -> holds.heldBy(preparation)
                // Shown in the series' enhancement setup, which resolves it; the page shows as it is meanwhile
                is ImageEnhancementRequirement -> {
                    logcat { "Page not enhanced with ${preset.value}: $preparation" }
                    null
                }
            }
        }
    }

    private suspend fun enhance(
        ready: ImageEnhancementPreparation.Ready,
        kept: KeptEnhancedImages?,
    ): ImageEnhancementExecution {
        enhancing.update { it + page }
        try {
            return feature.enhance(ready.enhancement, kept, onScreen)
        } finally {
            enhancing.update { it - page }
        }
    }
}
