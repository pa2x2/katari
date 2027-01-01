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
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.domain.extension.interactor.GetExtensionLanguages
import eu.kanade.domain.extension.interactor.GetExtensionsByType
import eu.kanade.domain.source.interactor.GetEnabledCatalogSources
import eu.kanade.domain.source.interactor.ToggleLanguage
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

    val filter: StateFlow<ExtensionFilterState> = combine(
        getExtensionLanguages.subscribe(),
        preferences.enabledLanguages.changes(),
        contentTypeFilterController.changes(),
        storeFilterController.changes(),
    ) { languages, enabledLanguages, contentTypes, stores ->
        ExtensionFilterState(
            languages = languages,
            enabledLanguages = SourceLanguages(enabledLanguages).keys,
            contentTypes = contentTypes,
            stores = stores,
        )
    }
        .resubscribeOnFailure(this@ExtensionsViewModel)
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), ExtensionFilterState())

    private val isRefreshing = MutableStateFlow(false)

    private val _replacement = MutableStateFlow<ExtensionReplacement?>(null)
    val replacement: StateFlow<ExtensionReplacement?> = _replacement.asStateFlow()

    private fun extensionMapper(
        steps: Map<String, InstallStep>,
        turnedOffSources: Set<Long>,
    ): (Extension) -> ExtensionUiModel.Item = { extension ->
        ExtensionUiModel.Item(
            extension = extension,
            installStep = steps[extension.pkgName] ?: InstallStep.Idle,
            sourcesTurnedOff = extension is Extension.Loaded && extension.sources.all { it.id in turnedOffSources },
        )
    }

    private val items = combine(
        _searchQuery
            .debounce(0.25.seconds)
            .map { searchQueryPredicate(it ?: "") },
        contentTypeFilterController.changes(),
        storeFilterController.changes(),
        combine(
            extensions.installSteps,
            getEnabledCatalogSources.subscribeTurnedOff().map { it.mapTo(HashSet()) { off -> off.source.id } },
            ::extensionMapper,
        ),
        getExtensions.subscribe(),
    ) { searchPredicate, contentTypeFilter, storeFilter, toItem, extensions ->
        val (_updates, _loaded, _available, _notLoaded) = extensions
        val predicate: (Extension) -> Boolean = {
            searchPredicate(it) && contentTypeFilter.matches(it, catalogueFeature) && storeFilter.matches(it)
        }
        buildMap {
            // Filters don't hide updates: the tab's badge and Update all count every one of them
            val updates = _updates.filter(searchPredicate).map(toItem)
            if (updates.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending), updates)
            }

            val notLoaded = _notLoaded.filter(predicate).map(toItem)
            if (notLoaded.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.extensions_not_loaded), notLoaded)
            }

            val loaded = _loaded.filter(predicate).map(toItem)
            if (loaded.isNotEmpty()) {
                put(ExtensionUiModel.Header.Resource(MR.strings.extensions_installed), loaded)
            }

            val languagesWithExtensions = _available
                .filter(predicate)
                .groupBy { sourceLanguageKey(it.lang) }
                .toSortedMap(LocaleHelper.comparator)
                .map { (lang, exts) ->
                    ExtensionUiModel.Header.Text(lang, LocaleHelper.getSourceDisplayName(lang, context)) to
                        exts.map(toItem)
                }
            if (languagesWithExtensions.isNotEmpty()) {
                putAll(languagesWithExtensions)
            }
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    val state: StateFlow<ExtensionListState> = combine(
        items,
        _searchQuery,
        filter,
        combine(isRefreshing, updatesCount, ::Pair),
    ) { items, searchQuery, filter, (isRefreshing, updates) ->
        ExtensionListState(
            isLoading = items == null,
            isRefreshing = isRefreshing,
            items = items.orEmpty(),
            updates = updates,
            searchQuery = searchQuery,
            filter = filter,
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

    fun resetFilters() {
        showAllContentTypes()
        showAllStores()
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

    /** [confirm] as for [ExtensionUninstalls.start]. */
    fun uninstallExtension(extension: Extension.Installed, confirm: Boolean) {
        viewModelScope.launchIO { uninstalls.start(extension, confirm) }
    }

    fun uninstallExtension(question: UninstallQuestion, everywhere: Boolean) {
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
