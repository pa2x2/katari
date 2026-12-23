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
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.SourceExtensionPackages
import eu.kanade.tachiyomi.ui.base.observation.ObservedItemStore
import eu.kanade.tachiyomi.ui.base.observation.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.service.LibraryPreferences
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

abstract class SearchViewModel(
    private val extensionPackages: SourceExtensionPackages,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val getEntry: GetEntry,
    private val preferences: SourcePreferences,
    private val catalogueFeature: EntryCatalogueFeature,
    private val network: NetworkConnectivity,
    libraryPreferences: LibraryPreferences,
    initialState: State = State(),
) : ViewModel() {

    /** The cover size of the results' shelves: Browse's. */
    val coverSize by preferences.browseCoverSize.asState(viewModelScope)

    val typeBadges by libraryPreferences.entryTypeBadge.asState(viewModelScope)

    val state: StateFlow<State>
        field = MutableStateFlow(initialState)

    // Subclasses can't reach the backing field (Kotlin forbids a visibility modifier on one), so their state
    // writes go through here.
    protected fun updateState(function: (State) -> State) {
        state.update(function)
    }

    private val coroutineDispatcher = Executors.newFixedThreadPool(5).asCoroutineDispatcher()
    private var searchJob: Job? = null

    // Bumped by every search. A source answering an earlier one can finish just as the next search starts, after its
    // job was cancelled, so its result is dropped by comparing generations where the state is updated.
    private val searchGeneration = AtomicLong()
    private val entryStore = ObservedItemStore<Long, Entry>(
        scope = viewModelScope + Dispatchers.IO,
        keyOf = Entry::id,
        observeItems = getEntry::subscribe,
    )

    private val enabledLanguages = SourceLanguages(preferences.enabledLanguages.get())
    private val disabledSources = preferences.disabledSources.get()
    private val highestContentRating = preferences.highestContentRating.get()
    protected val pinnedSources = preferences.pinnedSources.get()

    private var lastQuery: String? = null
    private var lastSourceFilter: SourceFilter? = null

    protected var extensionFilter: String? = null

    open val sortComparator = { map: Map<EntryCatalogueSourceInfo, SearchItemResult> ->
        compareBy<EntryCatalogueSourceInfo>(
            { (map[it] as? SearchItemResult.Success)?.isEmpty ?: true },
            { "${it.id}" !in pinnedSources },
            { "${it.name.lowercase()} (${it.language})" },
        )
    }

    init {
        viewModelScope.launch {
            preferences.globalSearchFilterState.changes().collectLatest { onlyShowHasResults ->
                state.update { it.copy(onlyShowHasResults = onlyShowHasResults) }
            }
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        coroutineDispatcher.close()
        super.onCleared()
    }

    @Composable
    fun getEntryState(initialEntry: Entry): androidx.compose.runtime.State<Entry> {
        return entryStore.collectAsState(initialEntry)
    }

    open fun getEnabledSources(): List<EntryCatalogueSourceInfo> {
        return catalogueFeature.sources()
            .filter { it.language in enabledLanguages && "${it.id}" !in disabledSources }
            .sortedWith(
                compareBy(
                    { "${it.id}" !in pinnedSources },
                    { "${it.name.lowercase()} (${it.language})" },
                ),
            )
    }

    private suspend fun getSelectedSources(): List<EntryCatalogueSourceInfo> {
        val enabledSources = getEnabledSources()

        val filter = extensionFilter
        if (filter.isNullOrEmpty()) {
            return enabledSources
        }

        val extensionSourceIds = extensionPackages.sourceIds(filter)
        return enabledSources.filter { it.id in extensionSourceIds }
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

    fun search() {
        val query = state.value.searchQuery
        val sourceFilter = state.value.sourceFilter

        if (query.isNullOrBlank()) return

        val sameQuery = this.lastQuery == query
        val nothingFailed = state.value.items.values.none { it is SearchItemResult.Error }
        if (sameQuery && this.lastSourceFilter == sourceFilter && nothingFailed) return

        this.lastQuery = query
        this.lastSourceFilter = sourceFilter

        searchJob?.cancel()
        val generation = searchGeneration.incrementAndGet()

        searchJob = viewModelScope.launchIO {
            val sources = getSelectedSources()

            // Reuse previous results if possible
            if (sameQuery) {
                val existingResults = state.value.items
                updateItems(
                    sources
                        .associateWith {
                            existingResults[it] as? SearchItemResult.Success ?: SearchItemResult.Loading
                        },
                )
            } else {
                updateItems(
                    sources
                        .associateWith { SearchItemResult.Loading },
                )
            }

            sources.map { source ->
                async {
                    if (state.value.items[source] !is SearchItemResult.Loading) {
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
        updateItem(source, SearchItemResult.Loading, generation)
        viewModelScope.launchIO { ask(source, query, generation) }
    }

    private suspend fun ask(source: EntryCatalogueSourceInfo, query: String, generation: Long) {
        val result = try {
            var found = searchSource(source, query)
            for (fallback in fallbackQueries(query)) {
                if (!found.isEmpty) break
                found = searchSource(source, fallback)
            }
            found
        } catch (e: Exception) {
            SearchItemResult.Error(e, offline = network.connectionProblem(e) == ConnectionProblem.Offline)
        }
        updateItem(source, result, generation)
    }

    private suspend fun searchSource(source: EntryCatalogueSourceInfo, query: String): SearchItemResult.Success {
        val searchResult = withContext(coroutineDispatcher) {
            catalogueFeature.search(EntryCatalogueSearchRequest(source.id, query))
        }
        val titles = when (searchResult) {
            is EntryCatalogueSearchResult.Success -> searchResult.entries
            is EntryCatalogueSearchResult.Unavailable -> emptyList()
            is EntryCatalogueSearchResult.Failed -> throw searchResult.cause
        }
            .let(::filterSearchResults)
            .let { networkToLocalEntry(it) }
            .filter { it.isRatedWithin(highestContentRating) }
        return SearchItemResult.Success(titles, query)
    }

    /** What to search a source for, one after another, when it has nothing for [query]. */
    protected open fun fallbackQueries(query: String): List<String> = emptyList()

    private fun updateItems(items: Map<EntryCatalogueSourceInfo, SearchItemResult>) {
        state.update {
            it.copy(
                items = items
                    .toSortedMap(sortComparator(items)),
            )
        }
    }

    // Sources finish concurrently, so each result is merged into the state it updates rather than into a snapshot.
    private fun updateItem(source: EntryCatalogueSourceInfo, result: SearchItemResult, generation: Long) {
        state.update {
            if (generation != searchGeneration.get()) return@update it
            val items = it.items + (source to result)
            it.copy(items = items.toSortedMap(sortComparator(items)))
        }
    }

    fun setMigrateDialog(currentId: Long, target: Entry) {
        viewModelScope.launchIO {
            val current = getEntry.await(currentId) ?: return@launchIO
            state.update { it.copy(dialog = Dialog.Migrate(target, current)) }
        }
    }

    protected open fun filterSearchResults(entries: List<Entry>): List<Entry> = entries

    fun clearDialog() {
        state.update { it.copy(dialog = null) }
    }

    @Immutable
    data class State(
        val from: Entry? = null,
        val searchQuery: String? = null,
        val sourceFilter: SourceFilter = SourceFilter.PinnedOnly,
        val onlyShowHasResults: Boolean = false,
        val items: Map<EntryCatalogueSourceInfo, SearchItemResult> = mapOf(),
        val dialog: Dialog? = null,
    ) {
        val progress: Int = items.count { it.value !is SearchItemResult.Loading }
        val total: Int = items.size
        val filteredItems = items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }

        /** Every source has answered, at least one without failing, and none found anything. */
        val nothingFound: Boolean = progress == total &&
            items.values.any { it is SearchItemResult.Success } &&
            items.values.none { it is SearchItemResult.Success && !it.isEmpty }

        /** Whatever went out to the network failed because there is none, which is said once rather than by each source. */
        val offline: Boolean = items.values.filterIsInstance<SearchItemResult.Error>()
            .let { failures -> failures.isNotEmpty() && failures.all { it.offline } }
    }

    sealed interface Dialog {
        data class Migrate(val target: Entry, val current: Entry) : Dialog
    }
}

enum class SourceFilter {
    All,
    PinnedOnly,
}

sealed interface SearchItemResult {
    data object Loading : SearchItemResult

    /** [offline] is whether the device had no network when the source was asked. */
    data class Error(
        val throwable: Throwable,
        val offline: Boolean,
    ) : SearchItemResult

    data class Success(
        val result: List<Entry>,
        val query: String,
    ) : SearchItemResult {
        val isEmpty: Boolean
            get() = result.isEmpty()
    }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || (this is Success && !this.isEmpty)
    }
}
