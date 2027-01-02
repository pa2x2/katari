package app.katari.entry.interactions.runtime

import app.katari.entry.interactions.download.EntryBulkDownloadCandidateProcessor
import app.katari.entry.interactions.download.EntryDownloadOptionsProcessor
import app.katari.entry.interactions.download.EntryDownloadOwnerResolver
import app.katari.entry.interactions.download.EntryDownloadProcessor
import app.katari.entry.interactions.download.EntrySourceDownloadProcessor
import app.katari.entry.interactions.enhance.EntryEnhanceProcessor
import app.katari.entry.interactions.image.EntryImageComponents
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import app.katari.entry.interactions.media.EntryMediaCacheProvider
import app.katari.entry.interactions.media.EntryViewerSettingsProvider
import app.katari.entry.interactions.navigation.EntryContinueProcessor
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.state.EntryBookmarkProcessor
import app.katari.entry.interactions.state.EntryConsumptionProcessor
import app.katari.entry.interactions.state.EntryPlaybackPreferencesProcessor
import app.katari.entry.interactions.state.EntryProgressProcessor
import app.katari.entry.interactions.translate.EntryTranslateProcessor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.repository.EntryRepository

@ContributesTo(AppScope::class)
@BindingContainer
object EntryInteractionRuntimeBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun interactions(
        openProcessors: Map<EntryType, EntryOpenProcessor>,
        continueProcessors: Map<EntryType, EntryContinueProcessor>,
        downloadProcessors: Map<EntryType, EntryDownloadProcessor>,
        downloadOptionsProcessors: Map<EntryType, EntryDownloadOptionsProcessor>,
        bulkDownloadCandidateProcessors: Map<EntryType, EntryBulkDownloadCandidateProcessor>,
        sourceDownloadProcessors: Map<Long, EntrySourceDownloadProcessor>,
        entryRepository: EntryRepository,
        consumptionProcessors: Map<EntryType, EntryConsumptionProcessor>,
        bookmarkProcessors: Map<EntryType, EntryBookmarkProcessor>,
        progressProcessors: Map<EntryType, EntryProgressProcessor>,
        playbackPreferencesProcessors: Map<EntryType, EntryPlaybackPreferencesProcessor>,
        childListProcessors: Map<EntryType, EntryChildListProcessor>,
        childProgressProcessors: Map<EntryType, EntryChildProgressProcessor>,
        missingChildGapProcessors: Map<EntryType, EntryMissingChildGapProcessor>,
        scanlatorFilterProcessors: Map<EntryType, EntryScanlatorFilterProcessor>,
        previewProcessors: Map<EntryType, EntryPreviewProcessor>,
        previewConfigurationProviders: Map<EntryType, EntryPreviewConfigurationProvider>,
        immersiveProcessors: Map<EntryType, EntryImmersiveProcessor>,
        libraryProgressProviders: Map<EntryType, EntryLibraryProgressProvider>,
        typePresentationProviders: Map<EntryType, EntryTypePresentationProvider>,
        viewerSettingsProviders: Map<EntryType, EntryViewerSettingsProvider>,
        mediaCacheProviders: Map<EntryType, EntryMediaCacheProvider>,
        statisticsProviders: Map<EntryType, EntryStatisticsProvider>,
        translateProcessors: Map<EntryType, EntryTranslateProcessor>,
        enhanceProcessors: Map<EntryType, EntryEnhanceProcessor>,
    ): EntryInteractions = DefaultEntryInteractions(
        openProcessors = openProcessors,
        continueProcessors = continueProcessors,
        downloadProcessors = downloadProcessors,
        downloadOptionsProcessors = downloadOptionsProcessors,
        bulkDownloadCandidateProcessors = bulkDownloadCandidateProcessors,
        sourceDownloadProcessors = sourceDownloadProcessors,
        downloadOwners = EntryDownloadOwnerResolver(entryRepository)::resolve,
        consumptionProcessors = consumptionProcessors,
        bookmarkProcessors = bookmarkProcessors,
        progressProcessors = progressProcessors,
        playbackPreferencesProcessors = playbackPreferencesProcessors,
        childListProcessors = childListProcessors,
        childProgressProcessors = childProgressProcessors,
        missingChildGapProcessors = missingChildGapProcessors,
        scanlatorFilterProcessors = scanlatorFilterProcessors,
        previewProcessors = previewProcessors,
        previewConfigurationProviders = previewConfigurationProviders,
        immersiveProcessors = immersiveProcessors,
        libraryProgressProviders = libraryProgressProviders,
        typePresentationProviders = typePresentationProviders,
        viewerSettingsProviders = viewerSettingsProviders,
        mediaCacheProviders = mediaCacheProviders,
        statisticsProviders = statisticsProviders,
        translateProcessors = translateProcessors,
        enhanceProcessors = enhanceProcessors,
    )

    @Provides
    fun imageComponents(installers: Set<EntryImageComponentInstaller>): EntryImageComponents =
        EntryImageComponents { components -> installers.forEach { it.install(components) } }
}
