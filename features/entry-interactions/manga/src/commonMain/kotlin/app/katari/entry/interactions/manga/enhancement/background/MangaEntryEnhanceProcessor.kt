package app.katari.entry.interactions.manga.enhancement.background

import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.enhancement.api.preparation.ImageEnhancementRequirement
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.request.ImageEnhancementRequest
import app.katari.enhancement.api.result.ImageEnhancementExecution
import app.katari.enhancement.api.result.KeptEnhancedImages
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.enhance.EntryEnhancePreparation
import app.katari.entry.interactions.enhance.EntryEnhanceProcessor
import app.katari.entry.interactions.manga.enhancement.artifact.MangaChapterEnhancementStore
import app.katari.entry.interactions.manga.reader.image.enhancement.PageFileImage
import app.katari.entry.interactions.manga.reader.image.source.isAnimatedPage
import app.katari.entry.interactions.manga.translation.pages.MangaDownloadedChapterPages
import app.katari.entry.interactions.manga.translation.pages.MangaDownloadedPage
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.image.ImageContentKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized
import java.io.IOException

/**
 * Enhances the pages of downloaded manga chapters with the series' upscaling and keeps them beside the download, where
 * the reader reads them before enhancing a page itself. [seriesPreset] is the series' upscaling preset, empty for off.
 */
internal class MangaEntryEnhanceProcessor(
    private val sourceManager: SourceManager,
    private val store: () -> MangaChapterEnhancementStore,
    private val pages: () -> MangaDownloadedChapterPages,
    private val catalog: () -> EnhancementCatalog,
    private val feature: () -> ImageEnhancementFeature,
    private val models: () -> ModelArtifactStore,
    private val seriesPreset: (Entry) -> Flow<String>,
) : EntryEnhanceProcessor {

    override val changes: Flow<Unit> = flow { emitAll(store().changes) }

    override suspend fun prepare(entry: Entry): EntryEnhancePreparation {
        val preset = seriesPreset(entry).first().takeIf(String::isNotEmpty)?.let(::EnhancementPresetId)
            ?: return EntryEnhancePreparation.Off
        val known = catalog().presets.value.any { it.id == preset }
        val missing = catalog().models(preset).any { models().installed(it) == null }
        return if (known && !missing) EntryEnhancePreparation.Ready(preset) else EntryEnhancePreparation.NeedsSetup
    }

    override fun upscalingOn(entry: Entry): Flow<Boolean> =
        seriesPreset(entry).map(String::isNotEmpty).distinctUntilChanged()

    override suspend fun enhancedChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        val preset = seriesPreset(entry).first().takeIf(String::isNotEmpty)?.let(::EnhancementPresetId)
            ?: return emptySet()
        val source = sourceManager.get(entry.source) ?: return emptySet()
        return store().enhancedChapters(chapters, entry, source, preset)
    }

    override suspend fun enhance(
        entry: Entry,
        chapter: EntryChapter,
        preset: EnhancementPresetId,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult {
        // The queue resumes in the background, possibly as the process starts and before the sources have loaded
        sourceManager.awaitInitialized()
        val source = sourceManager.get(entry.source)
            ?: return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.DownloadMissing)
        val kept = try {
            store().unfinished(chapter, entry, source)
        } catch (error: IOException) {
            logcat(LogPriority.WARN, error) { "Chapter ${chapter.id} has nowhere to keep enhanced pages" }
            return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.DownloadMissing)
        }
        val result = pages().use(chapter, entry, source) { chapterPages ->
            onProgress(EntryChapterWorkProgress(0, chapterPages.size))
            chapterPages.forEachIndexed { index, page ->
                enhance(page, preset, kept)?.let { return@use EntryChapterWorkResult.Failed(it) }
                onProgress(EntryChapterWorkProgress(index + 1, chapterPages.size))
            }
            EntryChapterWorkResult.Done
        } ?: return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.DownloadMissing)
        if (result != EntryChapterWorkResult.Done) return result
        return try {
            store().finish(chapter, entry, source, preset)
            EntryChapterWorkResult.Done
        } catch (error: IOException) {
            EntryChapterWorkResult.Failed(EntryChapterWorkFailure.Error(error.message))
        }
    }

    override suspend fun deleteEnhancement(entry: Entry, chapters: List<EntryChapter>) {
        val source = sourceManager.get(entry.source) ?: return
        chapters.forEach { store().delete(it, entry, source) }
    }

    /** Keeps [page] enhanced with [preset] in [kept]; returns why it couldn't be, or null once it is. */
    private suspend fun enhance(
        page: MangaDownloadedPage,
        preset: EnhancementPresetId,
        kept: KeptEnhancedImages,
    ): EntryChapterWorkFailure? {
        val bytes = withIOContext { page.read() }
        if (isAnimatedPage(bytes)) return null
        val decoder = ImageRegionDecoder.open(bytes.inputStream())
        if (decoder == null) {
            logcat(LogPriority.WARN) { "Page ${page.fileName} can't be decoded, so it is left as it is" }
            return null
        }
        return PageFileImage(decoder, ImageContentKey.sha256(bytes.inputStream())).use { image ->
            when (val preparation = feature().prepare(ImageEnhancementRequest(image, preset))) {
                is ImageEnhancementPreparation.Ready -> {
                    when (val result = feature().keep(preparation.enhancement, kept)) {
                        is ImageEnhancementExecution.Success -> null
                        is ImageEnhancementExecution.PreparationChanged -> EntryChapterWorkFailure.SetupRequired
                        is ImageEnhancementExecution.Unreachable -> EntryChapterWorkFailure.Error(message = null)
                        is ImageEnhancementExecution.Failed -> EntryChapterWorkFailure.Error(result.message)
                    }
                }
                // Only an image already as large as it is shown needs none, and pages enhanced ahead have no shown size
                ImageEnhancementPreparation.NotNeeded -> null
                is ImageEnhancementRequirement -> EntryChapterWorkFailure.SetupRequired
            }
        }
    }
}
