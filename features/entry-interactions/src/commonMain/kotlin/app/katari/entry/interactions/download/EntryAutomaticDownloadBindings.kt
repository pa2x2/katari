package app.katari.entry.interactions.download

import app.katari.entry.interactions.runtime.EntryInteractions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository

/**
 * Downloading what a refresh or a library update finds, kept apart from [EntryDownloadBindings] so that a platform
 * which doesn't host downloads still refreshes entries from their sources, its entry types answering as types
 * automatic downloads don't apply to.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object EntryAutomaticDownloadBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun automaticDownloadPolicy(
        entryChapterRepository: EntryChapterRepository,
        downloadPreferences: DownloadPreferences,
    ): EntryAutomaticDownloadPolicy = EntryAutomaticDownloadPolicy(
        entryChapterRepository = entryChapterRepository,
        downloadPreferences = downloadPreferences,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun automaticDownloadCoordinator(
        downloadProcessors: Map<EntryType, EntryDownloadProcessor>,
        interactions: EntryInteractions,
        sharedPolicy: EntryAutomaticDownloadPolicy,
        modes: EntryNewChapterModesRepository,
        getCategories: GetCategories,
    ): EntryAutomaticDownloadCoordinator = DefaultEntryAutomaticDownloadFeature(
        applicableTypes = downloadProcessors.keys,
        interaction = interactions.download,
        sharedPolicy = sharedPolicy,
        modes = modes,
        getCategories = getCategories,
    )

    @Provides
    internal fun automaticDownloadFeature(
        coordinator: EntryAutomaticDownloadCoordinator,
    ): EntryAutomaticDownloadFeature = coordinator
}
