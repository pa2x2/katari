package app.katari.entry.interactions.manga.runtime

import app.katari.core.archive.ArchiveOpener
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.entry.interactions.enhance.EntryEnhanceProcessor
import app.katari.entry.interactions.manga.download.DownloadProvider
import app.katari.entry.interactions.manga.enhancement.artifact.MangaChapterEnhancementStore
import app.katari.entry.interactions.manga.enhancement.background.MangaEntryEnhanceProcessor
import app.katari.entry.interactions.manga.translation.pages.MangaDownloadedChapterPages
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.runtime.EntryTypeKey
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.model.artifacts.api.ModelArtifactStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.source.service.SourceManager

/** Enhancing the pages of downloaded manga chapters, which every platform does the same way. */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaEnhanceBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun chapterEnhancementStore(provider: DownloadProvider): MangaChapterEnhancementStore =
        MangaChapterEnhancementStore(provider)

    @Provides
    internal fun enhanceProcessor(
        archives: ArchiveOpener,
        sourceManager: SourceManager,
        store: () -> MangaChapterEnhancementStore,
        downloadProvider: () -> DownloadProvider,
        catalog: () -> EnhancementCatalog,
        feature: () -> ImageEnhancementFeature,
        models: () -> ModelArtifactStore,
        settings: () -> MangaReaderSettings,
        binder: () -> ViewerSettingBinder,
    ): MangaEntryEnhanceProcessor = MangaEntryEnhanceProcessor(
        sourceManager = sourceManager,
        store = store,
        pages = { MangaDownloadedChapterPages(archives, downloadProvider()) },
        catalog = catalog,
        feature = feature,
        models = models,
        // The entry's overrides load before its binding starts, so the first value is already the series' own
        seriesPreset = { entry ->
            flow {
                emitAll(binder().initializeEntry(entry.id).bind(settings().display.pictureEnhancement.preset).state)
            }
                .map { it.effectiveValue }
        },
    )

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.MANGA)
    internal fun enhance(processor: MangaEntryEnhanceProcessor): EntryEnhanceProcessor = processor
}
