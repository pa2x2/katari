package eu.kanade.tachiyomi.ui.browse.extension

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import app.katari.core.platform.PlatformContext
import app.katari.domain.extension.model.ExtensionStore
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.source.EntrySourceHomeFeature
import app.katari.entry.interactions.source.EntrySourceHomeResolution
import app.katari.profiles.core.ProfileManager
import app.katari.sync.client.extension.InstalledExtensionLog
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.domain.extension.interactor.GetExtensionLanguages
import eu.kanade.domain.extension.interactor.GetExtensionsByType
import eu.kanade.domain.extension.interactor.LoadedExtensionOrder
import eu.kanade.domain.extension.model.InstalledExtensionSort
import eu.kanade.domain.extension.usage.GetSourceUsages
import eu.kanade.domain.extension.usage.SourceUsages
import eu.kanade.domain.source.interactor.GetEnabledCatalogSources
import eu.kanade.domain.source.interactor.ToggleIncognito
import eu.kanade.domain.source.interactor.ToggleLanguage
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.domain.source.interactor.TurnedOffSource
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.PendingExtensionUpdates
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.extension.model.ListedDownload
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.BrowseContentTypeFilterController
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.ExtensionUninstalls
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.UninstallQuestion
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import kotlin.time.Duration.Companion.seconds

@OptIn(FlowPreview::class)
@AssistedInject
class ExtensionsViewModel(
    @Assisted private val savedState: SavedStateHandle,
    private val context: PlatformContext,
    private val extensions: ExtensionManagement,
    pendingUpdates: PendingExtensionUpdates,
    private val getExtensions: GetExtensionsByType,
    private val getEnabledCatalogSources: GetEnabledCatalogSources,
    private val preferences: SourcePreferences,
    private val getExtensionLanguages: GetExtensionLanguages,
    private val toggleLanguage: ToggleLanguage,
    private val sourceHomeFeature: EntrySourceHomeFeature,
    private val catalogueFeature: EntryCatalogueFeature,
    private val contentTypeFilterController: BrowseContentTypeFilterController,
    private val storeFilterController: ExtensionStoreFilterController,
    private val uninstalls: ExtensionUninstalls,
    private val toggleSource: ToggleSource,
    private val toggleIncognito: ToggleIncognito,
    getSourceUsages: GetSourceUsages,
    installedExtensions: InstalledExtensionLog,
    profileManager: ProfileManager,
) : ViewModel() {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(ExtensionsViewModel::class)
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): ExtensionsViewModel = create(extras.createSavedStateHandle())

        fun create(savedState: SavedStateHandle): ExtensionsViewModel
    }

    private val _searchQuery = MutableStateFlow<String?>(savedState[SEARCH_QUERY_KEY])

    // Separate from [state] so BrowseTab's search bar and the tab's badges don't subscribe to the extension list
    val searchQuery: StateFlow<String?> = _searchQuery.asStateFlow()

    val updatesCount: StateFlow<Int> = combine(
        pendingUpdates.count,
        pendingUpdates.isAutoUpdateInProgress,
    ) { updates, inProgress ->
        if (inProgress) 0 else updates
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), 0)

    // Kept with the screen like the search: one left on for good would hide what the stores offer
    private val unusedOnly = savedState.getStateFlow(UNUSED_ONLY_KEY, false)

    val filter: StateFlow<ExtensionFilterState> = combine(
        getExtensionLanguages.subscribe(),
        preferences.enabledLanguages.changes(),
        contentTypeFilterController.changes(),
        storeFilterController.changes(),
        unusedOnly,
    ) { languages, enabledLanguages, contentTypes, stores, unusedOnly ->
        ExtensionFilterState(
            languages = languages,
            enabledLanguages = SourceLanguages(enabledLanguages).keys,
            contentTypes = contentTypes,
            stores = stores,
            unusedOnly = unusedOnly,
        )
    }
        .resubscribeOnFailure(this@ExtensionsViewModel)
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), ExtensionFilterState())

    private val isRefreshing = MutableStateFlow(false)

    private val _replacement = MutableStateFlow<ExtensionReplacement?>(null)
    val replacement: StateFlow<ExtensionReplacement?> = _replacement.asStateFlow()

    private val _selection = MutableStateFlow(emptySet<String>())

    /** The keys of the installed extensions picked for an action, all of them listed. */
    val selection: StateFlow<Set<String>> = _selection.asStateFlow()

    /** What a range starts from. */
    private var lastSelected: String? = null

    private fun extensionMapper(
        steps: Map<String, InstallStep>,
        turnedOffSources: Map<Long, TurnedOffSource>,
        incognito: Set<String>,
        usages: SourceUsages,
    ): (Extension) -> ExtensionUiModel.Item = { extension ->
        val loaded = extension as? Extension.Loaded
        val turnedOff = loaded?.sources.orEmpty().map { turnedOffSources[it.id] }
        ExtensionUiModel.Item(
            extension = extension,
            installStep = steps[extension.pkgName] ?: InstallStep.Idle,
            usage = loaded?.let(usages::of),
            sourcesTurnedOff = loaded != null && turnedOff.all { it != null },
            canTurnOn = turnedOff.any { it != null && !it.languageOff },
            isIncognito = loaded != null && loaded.pkgName in incognito,
        )
    }

    private class Filters(
        val unusedOnly: Boolean,
        val matches: (ExtensionUiModel.Item) -> Boolean,
    )

    private val filters: Flow<Filters> = combine(
        contentTypeFilterController.changes(),
        storeFilterController.changes(),
        unusedOnly,
    ) { contentTypes, stores, unusedOnly ->
        Filters(unusedOnly) { item ->
            contentTypes.matches(item.extension, catalogueFeature) && stores.matches(item.extension) &&
                (!unusedOnly || item.usage?.isUsed == false)
        }
    }

    private val installedOrder: Flow<Comparator<ExtensionUiModel.Item>> = combine(
        preferences.installedExtensionSort.changes(),
        installedExtensions.installTimes(),
    ) { sort, installTimes ->
        val byName = compareBy(LoadedExtensionOrder) { it: ExtensionUiModel.Item -> it.extension as Extension.Loaded }
        when (sort) {
            InstalledExtensionSort.NAME -> byName
            InstalledExtensionSort.LIBRARY_TITLES ->
                compareByDescending<ExtensionUiModel.Item> { it.usage?.titleCount ?: 0L }.then(byName)
            InstalledExtensionSort.LAST_READ ->
                compareByDescending<ExtensionUiModel.Item> { it.usage?.lastReadAt ?: 0L }.then(byName)
            InstalledExtensionSort.INSTALL_TIME ->
                compareByDescending<ExtensionUiModel.Item> { installTimes[it.extension.pkgName] ?: 0L }.then(byName)
        }
    }

    private val items = combine(
        _searchQuery
            .debounce(0.25.seconds)
            .map { searchQueryPredicate(it ?: "") },
        filters,
        installedOrder,
        combine(
            extensions.installSteps,
            getEnabledCatalogSources.subscribeTurnedOff().map { it.associateBy { off -> off.source.id } },
            preferences.incognitoExtensions.changes(),
            getSourceUsages.subscribe(),
            ::extensionMapper,
        ),
        getExtensions.subscribe(),
    ) { searchPredicate, filters, installedOrder, toItem, extensions ->
        val (_updates, _loaded, _available, _notLoaded) = extensions
        fun List<Extension>.shown() = filter(searchPredicate).map(toItem).filter(filters.matches)
        buildMap {
            // Filters don't hide updates: the tab's badge and Update all count every one of them. The unused ones are
            // listed with the rest of the unused, so that group has them all.
            val (unused, updates) = _updates
                .filter(searchPredicate)
                .map(toItem)
                .map { it.copy(matchesFilters = filters.matches(it)) }
                .partition { filters.unusedOnly && it.matchesFilters }
            if (updates.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending), updates)
            }

            val notLoaded = _notLoaded.shown()
            if (notLoaded.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.extensions_not_loaded), notLoaded)
            }

            val loaded = (unused + _loaded.shown()).sortedWith(installedOrder)
            if (loaded.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.extensions_installed), loaded)
            }

            val languagesWithExtensions = _available
                .shown()
                .groupBy { sourceLanguageKey((it.extension as Extension.Available).lang) }
                .toSortedMap(LocaleHelper.comparator)
                .mapKeys { (lang, _) ->
                    ExtensionUiModel.Header.Text(lang, LocaleHelper.getSourceDisplayName(lang, context))
                }
            if (languagesWithExtensions.isNotEmpty()) {
                putAll(languagesWithExtensions)
            }
        }
    }
        .onEach { groups ->
            val listed = groups.values.asSequence().flatten().mapTo(HashSet()) { it.key }
            _selection.update { keys ->
                if (listed.containsAll(keys)) keys else keys.filterTo(HashSet(), listed::contains)
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    val state: StateFlow<ExtensionListState> = combine(
        items,
        _searchQuery,
        filter,
        combine(isRefreshing, updatesCount, ::Pair),
        combine(
            preferences.installedExtensionSort.changes(),
            profileManager.profiles,
            profileManager.activeProfile,
            ::Triple,
        ),
    ) { items, searchQuery, filter, (isRefreshing, updates), (sort, profiles, activeProfile) ->
        ExtensionListState(
            isLoading = items == null,
            isRefreshing = isRefreshing,
            items = items.orEmpty(),
            updates = updates,
            searchQuery = searchQuery,
            filter = filter,
            sort = sort,
            openProfileId = activeProfile?.id,
            profileNames = profiles.associate { it.id to it.name },
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), ExtensionListState())

    init {
        viewModelScope.launchIO { findAvailableExtensions() }
    }

    fun searchQueryPredicate(query: String): (Extension) -> Boolean {
        val subqueries = query.split(",")
            .map { it.trim() }
            .filterNot { it.isBlank() }

        if (subqueries.isEmpty()) return { true }

        return { extension ->
            subqueries.any { subquery ->
                if (extension.name.contains(subquery, ignoreCase = true)) return@any true

                when (extension) {
                    is Extension.Loaded -> extension.sources.any { source ->
                        source.name.contains(subquery, ignoreCase = true) ||
                            (
                                sourceHomeFeature.resolve(
                                    source.id,
                                ) as? EntrySourceHomeResolution.Available
                                )?.url?.contains(
                                subquery,
                                ignoreCase = true,
                            ) ==
                            true ||
                            source.id == subquery.toLongOrNull()
                    }

                    is Extension.Available -> extension.sources.any {
                        it.name.contains(subquery, ignoreCase = true) ||
                            it.baseUrl.contains(subquery, ignoreCase = true) ||
                            it.id == subquery.toLongOrNull()
                    }

                    else -> false
                }
            }
        }
    }

    fun search(query: String?) {
        savedState[SEARCH_QUERY_KEY] = query
        _searchQuery.update { query }
    }

    fun toggleContentType(entryType: EntryType) {
        contentTypeFilterController.toggle(entryType)
    }

    fun toggleUnspecifiedContentType() {
        contentTypeFilterController.toggleUnspecified()
    }

    fun showAllContentTypes() {
        contentTypeFilterController.showAll()
    }

    fun toggleStore(store: ExtensionStore) {
        storeFilterController.toggle(filter.value.stores, store)
    }

    fun toggleLanguage(language: String) {
        toggleLanguage.await(language)
    }

    fun clearLanguages() {
        toggleLanguage.turnOff(filter.value.languages)
    }

    fun showAllStores() {
        storeFilterController.showAll()
    }

    fun setUnusedOnly(unusedOnly: Boolean) {
        savedState[UNUSED_ONLY_KEY] = unusedOnly
    }

    fun resetFilters() {
        showAllContentTypes()
        showAllStores()
        setUnusedOnly(false)
    }

    fun sortInstalled(sort: InstalledExtensionSort) {
        preferences.installedExtensionSort.set(sort)
    }

    fun toggleSelection(item: ExtensionUiModel.Item) {
        _selection.update { keys -> if (item.key in keys) keys - item.key else keys + item.key }
        lastSelected = item.key.takeIf { it in _selection.value }
    }

    /** Selects from the extension selected last up to and including [item], or [item] alone after no other. */
    fun selectRange(item: ExtensionUiModel.Item) {
        val keys = state.value.installed.map { it.key }
        val from = keys.indexOf(lastSelected?.takeIf { it in _selection.value })
        val to = keys.indexOf(item.key)
        if (to == -1) return
        _selection.update {
            it + if (from == -1) setOf(item.key) else keys.subList(minOf(from, to), maxOf(from, to) + 1)
        }
        lastSelected = item.key
    }

    /** Selects what the filters list, which leaves out an update shown in spite of them. */
    fun selectAll() {
        lastSelected = null
        _selection.value = state.value.installed.filter { it.matchesFilters }.mapTo(HashSet()) { it.key }
    }

    fun clearSelection() {
        lastSelected = null
        _selection.value = emptySet()
    }

    fun update(selected: ExtensionSelection) {
        clearSelection()
        selected.updates.forEach(::updateExtension)
    }

    fun turnSources(selected: ExtensionSelection, on: Boolean) {
        clearSelection()
        toggleSource.await(selected.loaded.flatMap { it.sources }.map { it.id }, enable = on)
    }

    fun setIncognito(selected: ExtensionSelection, incognito: Boolean) {
        clearSelection()
        selected.loaded.forEach { toggleIncognito.await(it.pkgName, incognito) }
    }

    fun updateAllExtensions() {
        viewModelScope.launchIO {
            extensions.installed()
                .filter { it.hasUpdate }
                .forEach(::updateExtension)
        }
    }

    /**
     * Installs [extension], unless that replaces a file extension another store installed: updates come only from the
     * store a file was installed from, so switching stores is asked first.
     */
    fun installExtension(extension: Extension.Available) {
        val installed = extensions.installed(extension.pkgName)
        if (extension.download is ListedDownload.File && installed != null) {
            _replacement.value = ExtensionReplacement(listing = extension, installed = installed)
            return
        }
        install(extension)
    }

    fun confirmReplacement() {
        _replacement.getAndUpdate { null }?.let { install(it.listing) }
    }

    fun dismissReplacement() {
        _replacement.value = null
    }

    private fun install(extension: Extension.Available) {
        viewModelScope.launchIO {
            val _ = extensions.install(extension).collectToInstallUpdate(extension)
        }
    }

    fun updateExtension(extension: Extension.Installed) {
        viewModelScope.launchIO {
            val _ = extensions.update(extension).collectToInstallUpdate(extension)
        }
    }

    fun reinstallExtension(extension: Extension.Installed) {
        viewModelScope.launchIO {
            val _ = extensions.reinstall(extension).collectToInstallUpdate(extension)
        }
    }

    fun cancelInstallUpdateExtension(extension: Extension) {
        extensions.cancelInstall(extension)
    }

    fun showInstallPrompt(extension: Extension) {
        extensions.showInstallPrompt(extension)
    }

    private suspend fun Flow<InstallStep>.collectToInstallUpdate(extension: Extension) =
        this
            .firstOrNull { it.isCompleted() }

    val uninstallQuestion: StateFlow<UninstallQuestion?> = uninstalls.question

    /** [agreed] as for [ExtensionUninstalls.start]. */
    fun uninstallExtensions(chosen: List<Extension.Installed>, agreed: Boolean = false) {
        viewModelScope.launchIO { uninstalls.start(chosen, agreed) }
    }

    fun uninstallExtensions(question: UninstallQuestion, everywhere: Boolean) {
        clearSelection()
        viewModelScope.launchIO { uninstalls.uninstall(question, everywhere) }
    }

    fun dismissUninstall() {
        uninstalls.dismiss()
    }

    fun findAvailableExtensions() {
        viewModelScope.launchIO {
            isRefreshing.update { true }

            extensions.refreshAvailable(refreshStores = true)

            // Fake slower refresh so it doesn't seem like it's not doing anything
            delay(1.seconds)

            isRefreshing.update { false }
        }
    }

    fun trustExtension(extension: Extension.NotLoaded) {
        extensions.trust(extension)
    }
}

private const val SEARCH_QUERY_KEY = "searchQuery"
private const val UNUSED_ONLY_KEY = "unusedOnly"
