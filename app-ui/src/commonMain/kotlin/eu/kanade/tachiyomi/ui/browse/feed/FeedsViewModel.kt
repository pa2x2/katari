package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedsResult
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.source.interactor.GetEnabledCatalogSources
import eu.kanade.domain.source.interactor.ToggleLanguage
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.domain.source.interactor.TurnedOffSource
import eu.kanade.domain.source.model.BUILTIN_LATEST_PRESET_ID
import eu.kanade.domain.source.model.BUILTIN_POPULAR_PRESET_ID
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedContentMode
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.SourceFeedSummary
import eu.kanade.domain.source.model.latestFeedPreset
import eu.kanade.domain.source.model.popularFeedPreset
import eu.kanade.domain.source.model.sourceFeedPreset
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogFilterLoader
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.service.SourceManager

@AssistedInject
class FeedsViewModel(
    @Assisted private val contentMode: SourceFeedContentMode,
    private val browseFeedService: BrowseFeedService,
    private val getEnabledCatalogSources: GetEnabledCatalogSources,
    private val sourceManager: SourceManager,
    private val activeProfileProvider: ActiveProfileProvider,
    private val toggleSource: ToggleSource,
    private val toggleLanguage: ToggleLanguage,
    private val catalogueFeature: EntryCatalogueFeature,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(contentMode: SourceFeedContentMode): FeedsViewModel
    }

    val state: StateFlow<FeedsViewModel.State>
        field = MutableStateFlow<FeedsViewModel.State>(State())

    private val filterLoader = CatalogFilterLoader(catalogueFeature)

    /** Sources whose filters were read, or are being read, since Add feed last opened; touched on the main thread. */
    private val sourcesCheckedForFilters = mutableSetOf<Long>()

    /**
     * Sources whose own feeds were read, or are being read, since Add feed or Manage feeds last opened; touched on the
     * main thread.
     */
    private val sourcesCheckedForFeeds = mutableSetOf<Long>()

    /** The tab's use, which the feeds it shows wait on before following another device. */
    val use = FeedUse()

    // The feed another device picked, shown once the person leaves the tab's feeds alone.
    private var pickedElsewhere: Job? = null

    // The saved pick, as last seen
    @Volatile
    private var savedPick: String? = null

    // The feed picked here, shown while the saved pick is still the one it replaced. The list of feeds and the pick are
    // saved apart, so the list can change, with a new feed added, before the pick does.
    @Volatile
    private var pickedHere: PickedHere? = null

    init {
        viewModelScope.launchIO {
            observeProfileAwareFeedState(
                activeProfileIdFlow = activeProfileProvider.activeProfileIdFlow,
                enabledSources = { getEnabledCatalogSources.subscribe(it) },
                turnedOffSources = { getEnabledCatalogSources.subscribeTurnedOff(it) },
                browseState = { browseFeedService.forProfile(it).state() },
                summaries = { profileId, feedIds -> browseFeedService.forProfile(profileId).summaries(feedIds) },
                sourcesLoaded = sourceManager.isInitialized,
                contentMode = contentMode,
            ).collectLatest { observedState ->
                val shown = state.value.selectedFeedId
                savedPick = observedState.selectedFeedId
                val here = pickedHere?.takeIf {
                    it.replaced == observedState.selectedFeedId && it.profileId == observedState.profileId
                }
                pickedHere = here
                state.update { state ->
                    val nextState = state.copy(
                        profileId = observedState.profileId,
                        sources = observedState.sources,
                        turnedOffSources = observedState.turnedOffSources,
                        missingSources = missingSources(observedState),
                        listedSources = observedState.listedSources,
                        presets = observedState.presets,
                        feeds = observedState.feeds,
                        summaries = observedState.summaries,
                        sourcesLoaded = observedState.sourcesLoaded,
                    )
                    val picked = resolveSelectedFeedId(observedState.selectedFeedId, nextState)
                    // Another device's pick waits while the person uses the feed shown (followPickedElsewhere)
                    val switchesUnderUse = shown != null && picked != shown &&
                        nextState.enabledFeeds.any { it.id == shown } &&
                        state.profileId == observedState.profileId &&
                        use.usedSince(use.now() - FeedUse.IDLE_MILLIS)
                    nextState.copy(selectedFeedId = here?.feedId ?: if (switchesUnderUse) shown else picked)
                }
                if (here == null) followPickedElsewhere(observedState.selectedFeedId)
                viewModelScope.launch { checkFeedsOfSources(observedState) }
            }
        }
    }

    /** Opens Add feed, with [sourceId]'s feeds shown where it is given. */
    fun showCreateDialog(sourceId: Long? = null) {
        // An extension updated since the sheet last opened may have gained or lost filters and feeds
        sourcesCheckedForFilters.clear()
        sourcesCheckedForFeeds.clear()
        state.update { it.copy(dialog = Dialog.AddFeed(sourceId)) }
    }

    fun showManageDialog() {
        sourcesCheckedForFeeds.clear()
        checkFeedsOfSources(state.value)
        state.update {
            if (it.feeds.isEmpty()) {
                it.copy(dialog = null)
            } else {
                it.copy(dialog = Dialog.ManageFeeds)
            }
        }
    }

    fun closeDialog() {
        state.update { it.copy(dialog = null) }
    }

    fun selectFeed(feedId: String) {
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO { browseFeedService.selectFeed(feedId) }
        show(feedId)
    }

    // A feed picked here shows at once; only a pick from another device waits until the person leaves the feeds alone
    private fun show(feedId: String) {
        val replaced = savedPick
        pickedHere = PickedHere(feedId, replaced, state.value.profileId).takeIf { feedId != replaced }
        pickedElsewhere?.cancel()
        state.update { it.copy(selectedFeedId = feedId) }
    }

    fun createFeed(source: Source, preset: SourceFeedPreset) {
        val browseFeedService = profileBrowseFeedService()
        val savesPreset = preset.sourceFeedId != null && preset !in state.value.presets
        closeDialog()
        viewModelScope.launchIO {
            if (savesPreset) browseFeedService.savePreset(preset)
            val feedId = browseFeedService.addFeed(
                sourceId = source.id,
                presetId = preset.id,
                contentMode = contentMode,
                sourceOffersFeeds = source.catalogue?.offersFeeds == true,
            )
            show(feedId)
        }
    }

    /** Stops telling, on [feedId], that its source offers feeds of its own. */
    fun closeSourceFeedsNote(feedId: String) {
        val feed = state.value.feeds.firstOrNull { it.id == feedId } ?: return
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO { browseFeedService.updateFeed(feed.copy(sourceFeedsNoted = true)) }
    }

    fun toggleFeed(feedId: String, enabled: Boolean) {
        val feed = state.value.feeds.firstOrNull { it.id == feedId } ?: return
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO {
            browseFeedService.updateFeed(feed.copy(enabled = enabled))
            if (enabled) show(feedId)
        }
    }

    fun setHidesLibraryItems(feedId: String, hide: Boolean) {
        val feed = state.value.feeds.firstOrNull { it.id == feedId } ?: return
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO { browseFeedService.updateFeed(feed.copy(hideInLibraryItems = hide)) }
    }

    fun renameFeed(feedId: String, title: String) {
        profileBrowseFeedService().renameFeed(feedId, title.trim().ifEmpty { null })
    }

    suspend fun removeFeed(feedId: String): BrowseFeedService.RemovedFeed? {
        return profileBrowseFeedService().removeFeed(feedId)
    }

    fun restoreFeed(removed: BrowseFeedService.RemovedFeed) {
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO { browseFeedService.restoreFeed(removed) }
    }

    fun reorderFeed(fromFeedId: String, toFeedId: String) {
        val browseFeedService = profileBrowseFeedService()
        val allFeeds = browseFeedService.feedsSnapshot()
        val fromIndex = allFeeds.indexOfFirst { it.id == fromFeedId }
        val toIndex = allFeeds.indexOfFirst { it.id == toFeedId }
        if (fromIndex == -1 || toIndex == -1) return
        browseFeedService.reorderFeed(fromIndex, toIndex)
    }

    /** The presets of feeds made from [source]'s catalogue. */
    fun cataloguePresetsFor(source: Source): List<SourceFeedPreset> {
        val builtin = buildList {
            add(popularFeedPreset(source.id))
            if (source.catalogue?.supportsLatest == true) {
                add(latestFeedPreset(source.id))
            }
        }
        val custom = state.value.presets.filter { it.sourceId == source.id && it.sourceFeedId == null }
        return builtin + custom
    }

    /** The presets of the feeds [source] offers, as last read; a feed already added keeps its saved filters. */
    fun offeredPresetsFor(source: Source): List<SourceFeedPreset> {
        val current = state.value
        return current.offeredFeeds[source.id].orEmpty().map { offered ->
            val preset = sourceFeedPreset(source.id, offered.id, offered.name)
            current.presets.firstOrNull { it.id == preset.id } ?: preset
        }
    }

    /**
     * Reads what Add feed offers for [source]: whether it has filters, so a filtered feed is offered only where there are
     * some, and the feeds it offers itself. A filter list that fails to load counts as having filters, as the catalogue
     * then offers the filter sheet to retry it.
     */
    fun checkSource(source: Source) {
        checkSourceFeeds(source.id, source.catalogue?.offersFeeds == true)
        if (!sourcesCheckedForFilters.add(source.id)) return
        viewModelScope.launchIO {
            val hasFilters = try {
                filterLoader.load(source.id).isNotEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                true
            }
            state.update { it.copy(sourceHasFilters = it.sourceHasFilters.putting(source.id, hasFilters)) }
        }
    }

    // The feeds a feed's source offers tell whether it still offers that feed, and its name in the source's words now
    private fun checkFeedsOfSources(observed: State) {
        observed.feeds
            .filter { feed -> observed.presetFor(feed)?.sourceFeedId != null }
            .map { it.sourceId }
            .distinct()
            .forEach { sourceId ->
                checkSourceFeeds(sourceId, observed.sourceFor(sourceId)?.catalogue?.offersFeeds == true)
            }
    }

    /** Reads [sourceId]'s feeds again, as once a feed of it failed to load because the source no longer offers it. */
    fun recheckSourceFeeds(sourceId: Long) {
        sourcesCheckedForFeeds.remove(sourceId)
        checkSourceFeeds(sourceId, offersFeeds = true)
    }

    private fun checkSourceFeeds(sourceId: Long, offersFeeds: Boolean) {
        if (!offersFeeds || !sourcesCheckedForFeeds.add(sourceId)) return
        val browseFeedService = profileBrowseFeedService()
        viewModelScope.launchIO {
            // A source that can't be asked leaves its feeds as they were, never marking them withdrawn
            val offered = (catalogueFeature.feeds(sourceId) as? EntryCatalogueFeedsResult.Available)?.feeds
                ?: return@launchIO
            state.update { it.copy(offeredFeeds = it.offeredFeeds.putting(sourceId, offered.toImmutableList())) }
            browseFeedService.presetsSnapshot()
                .filter { it.sourceId == sourceId && it.sourceFeedId != null }
                .forEach { preset ->
                    val name = offered.firstOrNull { it.id == preset.sourceFeedId }?.name ?: return@forEach
                    if (name != preset.name) browseFeedService.savePreset(preset.copy(name = name))
                }
        }
    }

    fun activeFeed(): SourceFeed? {
        val enabledFeeds = state.value.enabledFeeds
        return enabledFeeds.firstOrNull { it.id == state.value.selectedFeedId }
            ?: enabledFeeds.firstOrNull()
    }

    // A feed never picked in this tab shows the first, without picking it: that would override what the person picked
    // on a device whose pick hasn't arrived yet.
    private fun resolveSelectedFeedId(requestedId: String?, state: State): String? {
        val enabledFeeds = state.enabledFeeds
        return when {
            enabledFeeds.isEmpty() -> null
            requestedId != null && enabledFeeds.any { it.id == requestedId } -> requestedId
            else -> enabledFeeds.first().id
        }
    }

    /**
     * Shows [pickedId], the feed picked last on any device, once the person has left the tab's feeds alone, when it
     * isn't shown because it came while they were using another.
     */
    private fun followPickedElsewhere(pickedId: String?) {
        pickedElsewhere?.cancel()
        if (pickedId == null || pickedId == state.value.selectedFeedId) return
        if (state.value.enabledFeeds.none { it.id == pickedId }) return
        pickedElsewhere = viewModelScope.launchIO {
            use.awaitIdle()
            state.update {
                if (it.enabledFeeds.any { feed -> feed.id == pickedId }) it.copy(selectedFeedId = pickedId) else it
            }
        }
    }

    /** Turns on a feed's source, and its language where that's off too, which brings its feeds back. */
    fun turnOn(turnedOff: TurnedOffSource) {
        if (turnedOff.sourceOff) toggleSource.await(turnedOff.source.id, enable = true)
        if (turnedOff.languageOff) toggleLanguage.await(turnedOff.source.lang)
    }

    // Named as recorded when entries of the source were last seen, as the library names a missing source
    private fun missingSources(state: State): ImmutableList<Source> {
        if (!state.sourcesLoaded) return persistentListOf()
        val known = state.sources.map { it.id }.toSet() + state.turnedOffSources.map { it.source.id }
        return state.feeds
            .map { it.sourceId }
            .filterNot { it in known }
            .distinct()
            .map { sourceId ->
                val info = sourceManager.getDisplayInfo(sourceId)
                Source(id = sourceId, lang = info.lang, name = info.name, catalogue = null, isStub = true)
            }
            .toImmutableList()
    }

    private fun profileBrowseFeedService(): BrowseFeedService {
        return browseFeedService.forProfile(state.value.profileId ?: activeProfileProvider.activeProfileId)
    }

    sealed interface Dialog {
        data class AddFeed(val sourceId: Long? = null) : Dialog
        data object ManageFeeds : Dialog
    }

    private class PickedHere(val feedId: String, val replaced: String?, val profileId: Long?)

    @Immutable
    data class State(
        val profileId: Long? = null,
        val sources: ImmutableList<Source> = persistentListOf(),
        val turnedOffSources: ImmutableList<TurnedOffSource> = persistentListOf(),
        /** The sources of feeds that aren't installed; empty until sources load. */
        val missingSources: ImmutableList<Source> = persistentListOf(),
        /** Enabled sources as the Sources tab lists them, including the separate last-used entry. */
        val listedSources: ImmutableList<Source> = persistentListOf(),
        val presets: ImmutableList<SourceFeedPreset> = persistentListOf(),
        val feeds: ImmutableList<SourceFeed> = persistentListOf(),
        val summaries: ImmutableMap<String, SourceFeedSummary> = persistentMapOf(),
        val sourcesLoaded: Boolean = false,
        val selectedFeedId: String? = null,
        val dialog: Dialog? = null,
        /** Whether each source Add feed has shown has filters, as last read; a source not read yet is missing. */
        val sourceHasFilters: PersistentMap<Long, Boolean> = persistentMapOf(),
        /** The feeds each source offers, as last read; a source not read yet, or that couldn't be, is missing. */
        val offeredFeeds: PersistentMap<Long, ImmutableList<EntryFeed>> = persistentMapOf(),
    ) {
        /**
         * Whether the feed can be shown: its source is on and its preset is there, or sources haven't loaded yet. A feed
         * is kept while either is missing: a preset deleted here takes its feeds with it, and one that's missing may
         * still be on its way, as the feeds and presets change apart, also when another device's arrive.
         */
        fun isFeedValid(feed: SourceFeed): Boolean =
            !sourcesLoaded || (sourceFor(feed.sourceId) != null && presetFor(feed) != null)

        /** What keeps the feed's source from showing it; null while the source is on or before sources load. */
        fun unavailableSource(feed: SourceFeed): UnavailableFeedSource? {
            if (sourceFor(feed.sourceId) != null) return null
            turnedOffSources.firstOrNull { it.source.id == feed.sourceId }
                ?.let { return UnavailableFeedSource.TurnedOff(it) }
            return missingSources.firstOrNull { it.id == feed.sourceId }?.let(UnavailableFeedSource::NotInstalled)
        }

        val validFeeds: ImmutableList<SourceFeed>
            get() = feeds.filter(::isFeedValid).toImmutableList()

        val enabledFeeds: ImmutableList<SourceFeed>
            get() = validFeeds.filter { it.enabled }.toImmutableList()

        fun sourceFor(sourceId: Long): Source? = sources.firstOrNull { it.id == sourceId }

        /**
         * Whether [feed] leaves out entries already in the library, where [browseHides] is Browse's setting. A feed its
         * source offers lists releases, which matter most for the library's own entries, so it keeps them unless the
         * person sets otherwise.
         */
        fun hidesLibraryItems(feed: SourceFeed, browseHides: Boolean): Boolean {
            return feed.hideInLibraryItems ?: (browseHides && presetFor(feed)?.sourceFeedId == null)
        }

        /** Whether the feed's source no longer offers the feed it shows; false until the source's feeds are read. */
        fun isWithdrawn(feed: SourceFeed): Boolean {
            val sourceFeedId = presetFor(feed)?.sourceFeedId ?: return false
            val offered = offeredFeeds[feed.sourceId] ?: return false
            return offered.none { it.id == sourceFeedId }
        }

        /** Whether the feed, made from its source's catalogue, should say the source now offers feeds of its own. */
        fun tellsOfSourceFeeds(feed: SourceFeed): Boolean {
            if (feed.sourceFeedsNoted || presetFor(feed)?.sourceFeedId != null) return false
            return sourceFor(feed.sourceId)?.catalogue?.offersFeeds == true
        }

        /**
         * The feed's preset, also while its source is unavailable. Latest is there where the source has it, or where it
         * isn't installed and so can't tell.
         */
        fun presetFor(feed: SourceFeed): SourceFeedPreset? {
            val source = sourceFor(feed.sourceId) ?: unavailableSource(feed)?.source
            return when (feed.presetId) {
                BUILTIN_POPULAR_PRESET_ID -> popularFeedPreset(feed.sourceId)
                BUILTIN_LATEST_PRESET_ID ->
                    latestFeedPreset(feed.sourceId).takeIf { source?.catalogue?.supportsLatest != false }

                else -> presets.firstOrNull { it.id == feed.presetId && it.sourceId == feed.sourceId }
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeProfileAwareFeedState(
    activeProfileIdFlow: Flow<Long>,
    enabledSources: (Long) -> Flow<List<Source>>,
    browseState: (Long) -> Flow<BrowseFeedService.State>,
    sourcesLoaded: Flow<Boolean>,
    turnedOffSources: (Long) -> Flow<List<TurnedOffSource>> = { flowOf(emptyList()) },
    summaries: (profileId: Long, feedIds: List<String>) -> Flow<Map<String, SourceFeedSummary>> = { _, _ ->
        flowOf(emptyMap())
    },
    contentMode: SourceFeedContentMode = SourceFeedContentMode.Browse,
): Flow<FeedsViewModel.State> {
    return activeProfileIdFlow
        .distinctUntilChanged()
        .flatMapLatest { profileId ->
            val profileBrowseState = browseState(profileId)
            val profileSummaries = profileBrowseState
                .map { state -> state.feeds.map { it.id } }
                .distinctUntilChanged()
                .flatMapLatest { summaries(profileId, it) }
            combine(
                enabledSources(profileId),
                turnedOffSources(profileId),
                profileBrowseState,
                profileSummaries,
                sourcesLoaded,
            ) { sources, turnedOff, browseState, summaries, sourcesLoaded ->
                FeedsViewModel.State(
                    profileId = profileId,
                    sources = sources
                        .groupBy { it.id }
                        .values
                        .map { entries ->
                            entries.firstOrNull { !it.isUsedLast } ?: entries.first()
                        }
                        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                        .toImmutableList(),
                    listedSources = sources.toImmutableList(),
                    turnedOffSources = turnedOff.toImmutableList(),
                    presets = browseState.presets.toImmutableList(),
                    feeds = browseState.feeds
                        .filter { it.contentMode == contentMode }
                        .toImmutableList(),
                    summaries = summaries.toImmutableMap(),
                    sourcesLoaded = sourcesLoaded,
                    selectedFeedId = when (contentMode) {
                        SourceFeedContentMode.Browse -> browseState.selectedFeedId
                        SourceFeedContentMode.Video -> browseState.selectedVideoFeedId
                    },
                )
            }
        }
}
