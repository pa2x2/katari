package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.network.ConnectionProblem
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.connectionProblem
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchResult
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceInfo
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.SourceExtensionPackages
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.base.observation.ObservedItemStore
import eu.kanade.tachiyomi.ui.base.observation.collectAsState
import eu.kanade.tachiyomi.ui.browse.ContentTypeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

@AssistedInject
class GlobalSearchViewModel(
    @Assisted initialQuery: String,
    @Assisted initialExtensionFilter: String?,
    @Assisted entryType: EntryType?,
    @Assisted asksEverySource: Boolean,
    private val extensionPackages: SourceExtensionPackages,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val getEntry: GetEntry,
    private val preferences: SourcePreferences,
    private val catalogueFeature: EntryCatalogueFeature,
    private val network: NetworkConnectivity,
    libraryPreferences: LibraryPreferences,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            initialQuery: String,
            initialExtensionFilter: String?,
            entryType: EntryType?,
            asksEverySource: Boolean,
        ): GlobalSearchViewModel
    }

    /** The cover size of the results' shelves: Browse's. */
    val coverSize by preferences.browseCoverSize.asState(viewModelScope)

    val typeBadges by libraryPreferences.entryTypeBadge.asState(viewModelScope)

    val state: StateFlow<GlobalSearchViewModel.State>
        field = MutableStateFlow<GlobalSearchViewModel.State>(
            State(searchQuery = initialQuery, entryType = entryType, onlyEntryType = entryType != null),
        )

    private val coroutineDispatcher = Executors.newFixedThreadPool(5).asCoroutineDispatcher()
    private var searchJob: Job? = null

    // Bumped by every search. A source answering an earlier one can finish just as the next search starts, after its
    // job was cancelled, so its result is dropped by comparing generations where the state is updated.
    private val searchGeneration = AtomicLong()
    private val itemStore = ObservedItemStore<Long, GlobalSearchItem>(
        scope = viewModelScope + Dispatchers.IO,
        keyOf = GlobalSearchItem::id,
    ) { entryIds ->
        getEntry.subscribe(entryIds).map { entries -> entries.map(::GlobalSearchItem) }
    }

    private val enabledLanguages = SourceLanguages(preferences.enabledLanguages.get())
    private val disabledSources = preferences.disabledSources.get()
    private val highestContentRating = preferences.highestContentRating.get()
    private val pinnedSources = preferences.pinnedSources.get()

    private var lastQuery: String? = null
    private var lastSourceFilter: SourceFilter? = null
    private var lastShownType: EntryType? = null

    private var extensionFilter: String? = initialExtensionFilter

    private fun sortComparator(map: Map<EntryCatalogueSourceInfo, GlobalSearchItemResult>, shownType: EntryType?) =
        compareBy<EntryCatalogueSourceInfo>(
            { (map[it]?.ofType(shownType) as? GlobalSearchItemResult.Success)?.isEmpty ?: true },
            { "${it.id}" !in pinnedSources },
            { "${it.name.lowercase()} (${it.language})" },
        )

    init {
        updateHasPinnedSources()
        viewModelScope.launch {
            preferences.globalSearchFilterState.changes().collectLatest { onlyShowHasResults ->
                state.update { it.copy(onlyShowHasResults = onlyShowHasResults) }
            }
        }

        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            if (extensionFilter != null || asksEverySource) {
                // The extension filter takes the place of the pinned/all toggle.
                setSourceFilter(SourceFilter.All)
            } else {
                search()
            }
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        coroutineDispatcher.close()
        super.onCleared()
    }

    @Composable
    fun getItem(initialItem: GlobalSearchItem): androidx.compose.runtime.State<GlobalSearchItem> {
        return itemStore.collectAsState(initialItem)
    }

    // A source that doesn't say what it offers may have the type, so it stays.
    private fun getEnabledSources(shownType: EntryType?): List<EntryCatalogueSourceInfo> {
        val typeFilter = shownType?.let { ContentTypeFilter(entryTypes = setOf(it), includeUnspecified = true) }
        return catalogueFeature.sources()
            .filter { it.language in enabledLanguages || it.isLocal }
            .filterNot { it.isDisabled(disabledSources) }
            .filter { typeFilter?.matches(it.supportedEntryTypes) != false }
            .sortedWith(
                compareBy(
                    { "${it.id}" !in pinnedSources },
                    { "${it.name.lowercase()} (${it.language})" },
                ),
            )
    }

    private fun updateHasPinnedSources() {
        state.update { state ->
            state.copy(hasPinnedSources = getEnabledSources(state.shownType).any { it.isPinned(pinnedSources) })
        }
    }

    private suspend fun getSelectedSources(shownType: EntryType?): List<EntryCatalogueSourceInfo> {
        val enabledSources = getEnabledSources(shownType)

        val filter = extensionFilter
        if (filter.isNullOrEmpty()) {
            return enabledSources
        }

        val enabledIds = enabledSources.map { it.id }.toSet()
        val extensionSourceIds = extensionPackages.sourceIds(filter)
        return enabledSources.filter { it.id in extensionSourceIds && it.id in enabledIds }
    }

    fun updateSearchQuery(query: String?) {
        state.update { it.copy(searchQuery = query) }
    }

    fun setSourceFilter(filter: SourceFilter) {
        state.update { it.copy(sourceFilter = filter) }
        search()
    }

    fun toggleFilterResults() {
        preferences.globalSearchFilterState.toggle()
    }

    fun toggleOnlyEntryType() {
        state.update { it.copy(onlyEntryType = !it.onlyEntryType) }
        updateHasPinnedSources()
        search()
    }

    fun search() {
        val query = state.value.searchQuery
        val sourceFilter = state.value.sourceFilter
        val shownType = state.value.shownType

        if (query.isNullOrBlank()) return

        val sameQuery = this.lastQuery == query
        val nothingFailed = state.value.items.values.none { it is GlobalSearchItemResult.Error }
        if (sameQuery && this.lastSourceFilter == sourceFilter && this.lastShownType == shownType && nothingFailed) {
            return
        }

        this.lastQuery = query
        this.lastSourceFilter = sourceFilter
        this.lastShownType = shownType

        searchJob?.cancel()
        val generation = searchGeneration.incrementAndGet()

        searchJob = viewModelScope.launchIO {
            val sources = getSelectedSources(shownType)
                .let {
                    if (sourceFilter != SourceFilter.PinnedOnly) {
                        it
                    } else {
                        it.filter { source -> source.isPinned(pinnedSources) }
                    }
                }

            if (sameQuery) {
                val existingResults = state.value.items
                updateItems(
                    sources.associateWith {
                        existingResults[it] as? GlobalSearchItemResult.Success ?: GlobalSearchItemResult.Loading
                    },
                )
            } else {
                updateItems(
                    sources.associateWith { GlobalSearchItemResult.Loading },
                )
            }

            sources.map { source ->
                async {
                    if (state.value.items[source] !is GlobalSearchItemResult.Loading) {
                        return@async
                    }

                    ask(source, query, generation)
                }
            }
                .awaitAll()
        }
    }

    /** Asks [source], which failed, for the current search again. */
    fun retry(source: EntryCatalogueSourceInfo) {
        val query = lastQuery ?: return
        val generation = searchGeneration.get()
        updateItem(source, GlobalSearchItemResult.Loading, generation)
        viewModelScope.launchIO { ask(source, query, generation) }
    }

    private suspend fun ask(source: EntryCatalogueSourceInfo, query: String, generation: Long) {
        val result = try {
            GlobalSearchItemResult.Success(withContext(coroutineDispatcher) { searchSource(source, query) })
        } catch (e: Exception) {
            GlobalSearchItemResult.Error(e, offline = network.connectionProblem(e) == ConnectionProblem.Offline)
        }
        updateItem(source, result, generation)
    }

    private suspend fun searchSource(source: EntryCatalogueSourceInfo, query: String): List<GlobalSearchItem> {
        return when (val result = catalogueFeature.search(EntryCatalogueSearchRequest(source.id, query))) {
            is EntryCatalogueSearchResult.Success ->
                result.entries
                    .let { networkToLocalEntry(it) }
                    .filter { it.isRatedWithin(highestContentRating) }
                    .map(::GlobalSearchItem)
            is EntryCatalogueSearchResult.Unavailable -> emptyList()
            is EntryCatalogueSearchResult.Failed -> throw result.cause
        }
    }

    private fun updateItems(items: Map<EntryCatalogueSourceInfo, GlobalSearchItemResult>) {
        state.update {
            it.copy(
                items = items.toSortedMap(sortComparator(items, it.shownType)),
            )
        }
    }

    // Sources finish concurrently, so each result is merged into the state it updates rather than into a snapshot.
    private fun updateItem(source: EntryCatalogueSourceInfo, result: GlobalSearchItemResult, generation: Long) {
        state.update {
            if (generation != searchGeneration.get()) return@update it
            val items = it.items + (source to result)
            it.copy(items = items.toSortedMap(sortComparator(items, it.shownType)))
        }
    }

    @Immutable
    data class State(
        val searchQuery: String? = null,
        val sourceFilter: SourceFilter = SourceFilter.PinnedOnly,
        val onlyShowHasResults: Boolean = false,
        val items: Map<EntryCatalogueSourceInfo, GlobalSearchItemResult> = mapOf(),
        val hasPinnedSources: Boolean = true,
        /** The type of the entry the search started from, or null when it didn't start from one. */
        val entryType: EntryType? = null,
        val onlyEntryType: Boolean = false,
    ) {
        /** The only type the search asks for and shows, or null for every type. */
        val shownType: EntryType? = entryType.takeIf { onlyEntryType }
        val progress: Int = items.count { it.value !is GlobalSearchItemResult.Loading }
        val total: Int = items.size

        // Items keep every result a source found, so widening to every type shows them without asking again.
        private val shownResults = items.mapValues { (_, result) -> result.ofType(shownType) }
        val filteredItems = shownResults.filter { (_, result) -> result.isVisible(onlyShowHasResults) }

        /** Every source has answered, at least one without failing, and none found anything of the shown type. */
        val nothingFound: Boolean = progress == total &&
            shownResults.values.any { it is GlobalSearchItemResult.Success } &&
            shownResults.values.none { it is GlobalSearchItemResult.Success && !it.isEmpty }

        /** Whatever went out to the network failed because there is none, which is said once rather than by each source. */
        val offline: Boolean = items.values.filterIsInstance<GlobalSearchItemResult.Error>()
            .let { failures -> failures.isNotEmpty() && failures.all { it.offline } }
        val pinnedFilterHasNoSources: Boolean = sourceFilter == SourceFilter.PinnedOnly && !hasPinnedSources
    }
}

sealed interface GlobalSearchItemResult {
    data object Loading : GlobalSearchItemResult

    /** [offline] is whether the device had no network when the source was asked. */
    data class Error(
        val throwable: Throwable,
        val offline: Boolean,
    ) : GlobalSearchItemResult

    data class Success(
        val result: List<GlobalSearchItem>,
    ) : GlobalSearchItemResult {
        val isEmpty: Boolean
            get() = result.isEmpty()
    }

    /** Leaves out the results of other types than [type], when one is given. */
    fun ofType(type: EntryType?): GlobalSearchItemResult {
        if (type == null || this !is Success) return this
        return Success(result.filter { it.entryType == type })
    }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || (this is Success && !this.isEmpty)
    }
}

private val EntryCatalogueSourceInfo.isLocal: Boolean
    get() = id == LOCAL_SOURCE_ID

private fun EntryCatalogueSourceInfo.isDisabled(
    disabledSources: Set<String>,
): Boolean {
    return id.toString() in disabledSources
}

private fun EntryCatalogueSourceInfo.isPinned(
    pinnedSources: Set<String>,
): Boolean {
    return id.toString() in pinnedSources
}
