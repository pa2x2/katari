package eu.kanade.tachiyomi.ui.browse.extension.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import app.katari.entry.interactions.source.EntrySourceHomeFeature
import app.katari.entry.interactions.source.EntrySourceHomeResolution
import app.katari.library.search.librarySearchQuery
import app.katari.profiles.core.ProfileManager
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.extension.interactor.GetExtensionSources
import eu.kanade.domain.extension.usage.GetSourceUsages
import eu.kanade.domain.source.interactor.ToggleIncognito
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.domain.source.model.preset
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.ExtensionUninstalls
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.UninstallQuestion
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrl
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@AssistedInject
class ExtensionDetailsViewModel(
    @Assisted pkgName: String,
    private val context: PlatformContext,
    private val network: NetworkHelper,
    private val extensions: ExtensionManagement,
    private val getExtensionSources: GetExtensionSources,
    private val getLibraryEntries: GetLibraryEntries,
    private val toggleSource: ToggleSource,
    private val toggleIncognito: ToggleIncognito,
    private val preferences: SourcePreferences,
    private val catalogueFeature: EntryCatalogueFeature,
    private val sourceHomeFeature: EntrySourceHomeFeature,
    private val sourcePreferencesDestination: SourcePreferencesDestination,
    private val profileManager: ProfileManager,
    private val uninstalls: ExtensionUninstalls,
    private val getSourceUsages: GetSourceUsages,
    private val sourceManager: SourceManager,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(pkgName: String): ExtensionDetailsViewModel
    }

    /** The sources turned off when the page opened: they are listed last, and a switch pressed since moves no row. */
    private var offAtOpen: Set<Long>? = null

    val state: StateFlow<ExtensionDetailsState> = extensions.loaded
        .map { extensions -> extensions.firstOrNull { extension -> extension.pkgName == pkgName } }
        .distinctUntilChanged()
        .flatMapLatest { extension ->
            if (extension == null) return@flatMapLatest flowOf(ExtensionDetailsState.Uninstalled)
            combine(
                subscribeToSources(extension),
                usage(extension),
                preferences.incognitoExtensions.changes().map { pkgName in it }.distinctUntilChanged(),
                profileManager.activeProfile.map { it?.name.orEmpty() }.distinctUntilChanged(),
            ) { sources, usage, isIncognito, profileName ->
                ExtensionDetailsState.Success(
                    extension = extension,
                    isIncognito = isIncognito,
                    sources = sources,
                    usage = usage,
                    website = website(extension),
                    profileName = profileName,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), ExtensionDetailsState.Loading)

    private val loadedExtension: Extension.Loaded?
        get() = (state.value as? ExtensionDetailsState.Success)?.extension

    private fun subscribeToSources(
        extension: Extension.Loaded,
    ): Flow<ImmutableList<ExtensionDetailsSourceUiModel>> {
        return combine(
            getExtensionSources.subscribe(extension),
            getLibraryEntries.subscribeHiddenBySource().onStart { emit(emptyMap()) },
        ) { sources, hiddenTitles ->
            val listedLast = offAtOpen
                ?: sources.filterNot { it.enabled }.mapTo(mutableSetOf()) { it.source.id }.also { offAtOpen = it }
            sources
                .sortedWith(
                    compareBy(
                        { it.source.id in listedLast },
                        { item ->
                            item.source.name.takeIf { item.labelAsName }
                                ?: LocaleHelper.getSourceDisplayName(
                                    catalogueSource(item.source.id)?.language.orEmpty(),
                                    context,
                                ).lowercase()
                        },
                    ),
                )
                .map { source ->
                    val catalogueSource = catalogueSource(source.source.id)
                    ExtensionDetailsSourceUiModel(
                        id = source.source.id,
                        name = source.source.name,
                        lang = catalogueSource?.language.orEmpty(),
                        labelAsName = source.labelAsName,
                        sharesName = sources.count { it.source.name == source.source.name } > 1,
                        enabled = source.enabled,
                        hiddenTitles = if (source.enabled) 0 else hiddenTitles[source.source.id] ?: 0,
                        hasCatalogue = catalogueSource != null,
                        hasSettings = sourcePreferencesDestination.isAvailable(source.source.id),
                        supportedEntryTypes = catalogueSource?.supportedEntryTypes,
                    )
                }
                .toImmutableList()
        }
            .resubscribeOnFailure(this@ExtensionDetailsViewModel) {
                emit(persistentListOf())
            }
    }

    private fun usage(extension: Extension.Loaded): Flow<ExtensionUsageUiModel> = combine(
        getSourceUsages.subscribe(),
        profileManager.profiles,
        profileManager.activeProfile,
        preferences.savedFeedPresets.changes(),
    ) { usages, profiles, activeProfile, presets ->
        val usage = usages.of(extension)
        ExtensionUsageUiModel(
            usage = usage,
            openProfileId = activeProfile?.id,
            profileNames = profiles.associate { it.id to it.name },
            librarySearch = activeProfile
                ?.let { usages.sourcesWithTitles(extension, it.id) }
                ?.takeIf { it.isNotEmpty() }
                ?.joinToString(" || ") { sourceManager.getDisplayInfo(it).librarySearchQuery() },
            feeds = usage.feedsByProfile[activeProfile?.id].orEmpty().mapNotNull { feed ->
                feed.preset(presets)?.let { ExtensionUsageUiModel.Feed(feed.title, it) }
            },
        )
    }

    private fun website(extension: Extension.Loaded): String? {
        if (extension.form !is InstalledForm.File) return null
        return extension.sources.firstNotNullOfOrNull { source ->
            (sourceHomeFeature.resolve(source.id) as? EntrySourceHomeResolution.Available)?.url
        }
    }

    private fun catalogueSource(sourceId: Long) =
        (catalogueFeature.source(sourceId) as? EntryCatalogueSourceResolution.Available)?.source

    fun clearCookies() {
        val extension = loadedExtension ?: return

        val urls = extension.sources
            .mapNotNull { source ->
                (sourceHomeFeature.resolve(source.id) as? EntrySourceHomeResolution.Available)?.url
            }
            .distinct()

        val cleared = urls.sumOf {
            try {
                network.cookieJar.remove(it.toHttpUrl())
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to clear cookies for $it" }
                0
            }
        }

        logcat { "Cleared $cleared cookies for: ${urls.joinToString()}" }
    }

    /**
     * Deletes the settings of every source of the extension in the active profile, logins and saved data included, then
     * calls [onCleared].
     */
    fun clearData(onCleared: () -> Unit) {
        val extension = loadedExtension ?: return
        viewModelScope.launchIO {
            extensions.clearData(extension)
            withUIContext { onCleared() }
        }
    }

    fun uninstallExtension() {
        val extension = loadedExtension ?: return
        viewModelScope.launchIO { uninstalls.start(listOf(extension)) }
    }

    val uninstallQuestion: StateFlow<UninstallQuestion?> = uninstalls.question

    fun uninstallExtension(question: UninstallQuestion, everywhere: Boolean) {
        viewModelScope.launchIO { uninstalls.uninstall(question, everywhere) }
    }

    fun dismissUninstall() {
        uninstalls.dismiss()
    }

    fun useForSource(sourceKey: Long) {
        loadedExtension?.pkgName?.let { packageName -> extensions.chooseSourceProvider(packageName, sourceKey) }
    }

    fun toggleSource(sourceId: Long) {
        toggleSource.await(sourceId)
    }

    fun toggleSources(enable: Boolean) {
        loadedExtension?.sources
            ?.map { it.id }
            ?.let { toggleSource.await(it, enable) }
    }

    fun toggleIncognito(enable: Boolean) {
        loadedExtension?.pkgName?.let { packageName ->
            toggleIncognito.await(packageName, enable)
        }
    }
}
