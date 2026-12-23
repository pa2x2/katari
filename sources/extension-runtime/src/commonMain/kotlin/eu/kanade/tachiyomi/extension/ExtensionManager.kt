package eu.kanade.tachiyomi.extension

import app.katari.core.common.GlobalCustomPreferences
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.domain.extension.interactor.UpdateExtensionStores
import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.StoreListings
import app.katari.domain.extension.repository.ExtensionStoreRepository
import app.katari.profiles.core.ProfileConstants
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import eu.kanade.domain.extension.interactor.TrustExtension
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.claims.RetiredSources
import eu.kanade.tachiyomi.extension.claims.SourceClaims
import eu.kanade.tachiyomi.extension.claims.unclaimedSources
import eu.kanade.tachiyomi.extension.file.FileExtensionKind
import eu.kanade.tachiyomi.extension.file.FileExtensionRestore
import eu.kanade.tachiyomi.extension.file.RestoredFileExtension
import eu.kanade.tachiyomi.extension.installer.ExtensionInstallOperation
import eu.kanade.tachiyomi.extension.installer.ExtensionInstallRouting
import eu.kanade.tachiyomi.extension.installer.routing
import eu.kanade.tachiyomi.extension.kind.ExtensionKinds
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.extension.model.InstalledForm
import eu.kanade.tachiyomi.extension.platform.ExtensionFiles
import eu.kanade.tachiyomi.extension.platform.ExtensionHostStart
import eu.kanade.tachiyomi.extension.platform.ExtensionInstallEvents
import eu.kanade.tachiyomi.extension.platform.ExtensionNotices
import eu.kanade.tachiyomi.extension.platform.ExtensionPackageInstaller
import eu.kanade.tachiyomi.extension.store.ListedSource
import eu.kanade.tachiyomi.extension.store.findListing
import eu.kanade.tachiyomi.extension.store.findUpdate
import eu.kanade.tachiyomi.extension.store.listedSourcesByKey
import eu.kanade.tachiyomi.extension.store.newestListingPerOrigin
import eu.kanade.tachiyomi.extension.store.pickStore
import eu.kanade.tachiyomi.extension.update.ExtensionAutoUpdater
import eu.kanade.tachiyomi.extension.util.ExtensionInstallEventHandling
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller
import eu.kanade.tachiyomi.extension.util.ExtensionLoader
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.repository.SourceRepository
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The manager of extensions installed as another apk which extend the available sources. It handles
 * the retrieval of remotely available extensions as well as installing, updating and removing them.
 * To avoid malicious distribution, every extension must be signed and it will only be loaded if its
 * signature is trusted, otherwise the user will be prompted with a warning to trust it before being
 * loaded.
 */
class ExtensionManager(
    private val loader: ExtensionLoader,
    private val hostStart: ExtensionHostStart,
    private val kinds: ExtensionKinds,
    private val packageInstaller: ExtensionPackageInstaller,
    private val installEvents: ExtensionInstallEvents,
    private val notices: ExtensionNotices,
    private val files: ExtensionFiles,
    private val preferences: SourcePreferences,
    private val globalPreferences: GlobalSourcePreferences,
    private val trustExtension: TrustExtension,
    private val profileDatabase: ProfileDatabase,
    private val profileStore: ProfileStore,
    private val extensionStoreRepository: ExtensionStoreRepository,
    private val updateExtensionStores: UpdateExtensionStores,
    private val customPreferences: GlobalCustomPreferences,
    private val networkHelper: Lazy<NetworkHelper>,
    private val sourceClaims: SourceClaims,
    private val sourceIdentities: SourceIdentityRepository,
    // Lazy since the source repository reads installed sources from the source manager, which is built on this
    private val sourceRepository: Lazy<SourceRepository>,
    private val scope: CoroutineScope,
    private val network: NetworkConnectivity,
) {

    private val isInitialized = MutableStateFlow(false)

    // A full load replaces both maps, so every other change to them waits for it and applies on top instead of
    // being overwritten
    private val loadMutex = Mutex()

    // What the loader made of every installed extension, each loaded one with all its sources. The published maps
    // are derived from these by publishExtensions, which settles which extension provides a source two of them have.
    private var claimingExtensions = emptyMap<String, Extension.Loaded>()

    /** [claimingExtensions] as [publishExtensions] last saw them, to tell which sources they let go of. */
    private var publishedClaims = emptyList<Extension.Loaded>()
    private val retiredSources = RetiredSources()
    private var failedExtensions = emptyMap<String, Extension.NotLoaded>()

    // Trusting an extension is when its sources first show up, so they're hidden in the other profiles then
    private val trustedPkgNames = ConcurrentHashMap.newKeySet<String>()

    /**
     * The installer which installs, updates and uninstalls the extensions.
     */
    private val installer by lazy {
        ExtensionInstaller(scope, networkHelper, packageInstaller, loader, kinds, files, installEvents, network)
    }

    private val fileExtensionRestore by lazy { FileExtensionRestore(installer, kinds, notices) }

    private val autoUpdater by lazy { ExtensionAutoUpdater(installer, notices) }

    // Null until the stores first load
    @Volatile
    private var stores: List<ExtensionStore>? = null

    private val loadedExtensionMapFlow = MutableStateFlow(emptyMap<String, Extension.Loaded>())
    val loadedExtensionsFlow = loadedExtensionMapFlow.mapExtensionsOnceInitialized()

    // Every store's listing, since stores with different signing keys, or unsigned stores, can list the same extension
    private val availableExtensionListFlow = MutableStateFlow(emptyList<Extension.Available>())
    val availableExtensionsFlow = availableExtensionListFlow
        .map { it.newestListingPerOrigin(kinds) }
        .stateIn(scope, WhileSubscribed(5_000), emptyList())

    private val unreadableStoreListFlow = MutableStateFlow(emptyList<ExtensionStore>())

    /** The added stores whose lists couldn't be read the last time they were read (D113). */
    val unreadableStoresFlow = unreadableStoreListFlow.asStateFlow()

    @Volatile
    private var hasFetchedListings = false

    private val readEveryListing get() = hasFetchedListings && unreadableStoreListFlow.value.isEmpty()

    private val notLoadedExtensionMapFlow = MutableStateFlow(emptyMap<String, Extension.NotLoaded>())
    val notLoadedExtensionsFlow = notLoadedExtensionMapFlow.mapExtensionsOnceInitialized()

    /** The name of the store each loaded source's extension came from, by source key. Sideloaded ones have none. */
    val sourceStoreNames: StateFlow<Map<Long, String>> = loadedExtensionMapFlow
        .map { extensions ->
            extensions.values
                .flatMap { extension ->
                    val storeName = extension.store?.name ?: return@flatMap emptyList()
                    extension.sources.map { it.id to storeName }
                }
                .toMap()
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val isAutoUpdateInProgress: StateFlow<Boolean>
        get() = autoUpdater.isInProgress
    private val updateCheckInProgress = AtomicBoolean(false)
    private val _pendingUpdatesCount = MutableStateFlow(globalPreferences.extensionUpdatesCount.get())
    val pendingUpdatesCount: StateFlow<Int> = _pendingUpdatesCount.asStateFlow()

    init {
        scope.launch {
            hostStart.awaitStarted()
            loadExtensions()
            installEvents.register(ExtensionInstallEventHandling(loader, InstallationListener(), scope)::onEvent)

            // Everything the load decision rests on can change while running, so decide again. Content warnings
            // belong to the active profile, so switching to a profile that allows different ones reloads too.
            merge(
                trustExtension.changes(),
                combine(
                    preferences.enabledContentWarnings.changes(),
                    preferences.applyContentWarningsToInstalled.changes(),
                    ::Pair,
                )
                    .distinctUntilChanged()
                    .drop(1)
                    .map {},
            )
                .collectLatest { loadExtensions() }
        }

        // Store listings are only fetched now and then, so a store renamed or removed in between would stay on the
        // extensions that came from it. Assigned stores would be lost to the initial load if it finished later.
        scope.launch {
            isInitialized.first { it }
            extensionStoreRepository.getAllAsFlow().collect(::assignStores)
        }

        // Stores are added and removed by sync and restore as well as on their screen, and what they list is what
        // missing sources are installed from, so the listings follow the stores whoever changed them
        scope.launch {
            extensionStoreRepository.getAllAsFlow()
                .map { stores -> stores.mapTo(HashSet()) { it.indexUrl } }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest { findAvailableExtensions() }
        }
    }

    private var subLanguagesEnabledOnFirstRun = preferences.enabledLanguages.isSet()

    suspend fun getLoadedExtensions(): List<Extension.Loaded> {
        isInitialized.first { it }
        return loadedExtensionMapFlow.value.values.toList()
    }

    fun getInstalledExtension(pkgName: String): Extension.Installed? {
        return loadedExtensionMapFlow.value[pkgName] ?: notLoadedExtensionMapFlow.value[pkgName]
    }

    suspend fun getNotLoadedExtensions(): List<Extension.NotLoaded> {
        isInitialized.first { it }
        return notLoadedExtensionMapFlow.value.values.toList()
    }

    fun getExtensionPackage(sourceId: Long): String? {
        return loadedExtensionMapFlow.value.values.find { extension ->
            extension.sources.any { it.id == sourceId }
        }
            ?.pkgName
    }

    fun getExtensionPackageAsFlow(sourceId: Long): Flow<String?> {
        return loadedExtensionsFlow.map { extensions ->
            extensions.find { extension ->
                extension.sources.any { it.id == sourceId }
            }
                ?.pkgName
        }
    }

    private val listedSources = MutableStateFlow<Map<Long, ListedSource>>(emptyMap())

    /** A store's listing of the extension that provides each source the stores list, by the source's key. */
    val listingsBySource: Flow<Map<Long, Extension.Available>> =
        listedSources.map { sources -> sources.mapValues { it.value.listing } }

    /** What a store that couldn't be read listed the last time stays, and what a removed store listed goes. */
    private suspend fun updateListedSources(listings: StoreListings) {
        val unreadable = listings.unreadable.mapTo(HashSet()) { it.indexUrl }
        val kept = listedSources.value.filterValues { it.listing.store.indexUrl in unreadable }
        listedSources.value = kept + listedSourcesByKey(listings.available, sourceIdentities.findAll())
    }

    fun getSourceData(id: Long): StubSource? = listedSources.value[id]?.stub

    private val firstFetch = Mutex()

    /** Reads what the stores list, unless it was read since the app started. */
    suspend fun fetchListingsOnce() {
        firstFetch.withLock {
            if (!hasFetchedListings) findAvailableExtensions()
        }
    }

    /**
     * Loads and registers the installed extensions. Safe to call again: every extension is judged
     * again, so one can move between loaded and not loaded in either direction, while extensions
     * that still pass keep the instances they already had.
     */
    private suspend fun loadExtensions() = loadMutex.withLock {
        try {
            val extensions = loader.loadExtensions(claimingExtensions)
            val loadedExtensions = extensions
                .filterIsInstance<Extension.Loaded>()
                .associateBy { it.pkgName }

            loadedExtensions.values
                .filter { it.pkgName in trustedPkgNames }
                .forEach { extension ->
                    trustedPkgNames -= extension.pkgName
                    initializeExtensionVisibility(
                        key = SourcePreferences.HIDDEN_SOURCES_KEY,
                        sourceIds = extension.sources.mapTo(HashSet()) { it.id.toString() },
                    )
                }

            // Newly loaded extensions have no status derived from the stores and their listings yet
            val availableExtensions = availableExtensionListFlow.value
            claimingExtensions = loadedExtensions.mapValues { (_, extension) ->
                extension.withStatus(availableExtensions)
            }
            failedExtensions = extensions
                .filterIsInstance<Extension.NotLoaded>()
                .associate { it.pkgName to it.withStatus(availableExtensions) }
            publishExtensions()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to load extensions" }
        } finally {
            // Anything waiting on the extensions would otherwise wait forever after a failed load
            isInitialized.value = true
        }
        updatePendingUpdatesCount()
    }

    /**
     * Finds the available extensions in the stores and updates [availableExtensionListFlow].
     *
     * @param forceRefresh whether to refresh the stores themselves first.
     */
    suspend fun findAvailableExtensions(forceRefresh: Boolean = false) {
        val listings = try {
            if (forceRefresh) {
                updateExtensionStores()
            }
            fetchExtensions()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            withUIContext { notices.storesUnreachable() }
            return
        }
        if (listings.unreadable.isNotEmpty()) withUIContext { notices.storesUnreachable() }

        setAvailableExtensions(listings)
    }

    /**
     * Refreshes the stores and their listings like [findAvailableExtensions], then installs or prompts the
     * updates of the installed extensions, loaded or not, as the user chose. Stays silent when the stores
     * can't be reached, and returns false then.
     */
    suspend fun checkForUpdates(): Boolean {
        if (!updateCheckInProgress.compareAndSet(false, true)) return true

        try {
            val listings = try {
                updateExtensionStores()
                fetchExtensions()
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                return false
            }

            isInitialized.first { it }
            setAvailableExtensions(listings)

            val availableExtensions = availableExtensionListFlow.value
            val candidates = (loadedExtensionMapFlow.value.values + notLoadedExtensionMapFlow.value.values)
                .filter { it.hasUpdate }
                .mapNotNull { installed ->
                    installed.findUpdate(availableExtensions, kinds)
                        ?.let { ExtensionAutoUpdater.Candidate(installed, it) }
                }
            if (candidates.isEmpty()) return true

            if (customPreferences.extensionsAutoUpdates.get()) {
                // Install events may still be on their way when the installs finish
                autoUpdater.install(candidates, afterInstalls = ::loadExtensions)
            } else {
                notices.promptUpdates(candidates.map { it.installed.name })
            }
            return true
        } finally {
            updateCheckInProgress.set(false)
        }
    }

    /**
     * Installs a restored backup's file extensions from their stores, which were restored with it, in the background:
     * the restore ends without waiting for the downloads.
     */
    fun installFromBackup(restored: List<RestoredFileExtension>) {
        if (restored.isEmpty()) return
        scope.launch {
            findAvailableExtensions(forceRefresh = true)
            isInitialized.first { it }
            fileExtensionRestore.install(restored, availableExtensionListFlow.value) {
                getInstalledExtension(it) != null
            }
        }
    }

    private suspend fun fetchExtensions(): StoreListings {
        return withIOContext { extensionStoreRepository.fetchExtensions() }
    }

    private suspend fun setAvailableExtensions(listings: StoreListings) {
        val extensions = listings.available
        enableAdditionalSubLanguages(extensions)
        availableExtensionListFlow.value = extensions
        unreadableStoreListFlow.value = listings.unreadable
        hasFetchedListings = true
        refreshStatuses()
        updateListedSources(listings)
    }

    /**
     * Enables the additional sub-languages in the app first run. This addresses
     * the issue where users still need to enable some specific languages even when
     * the device language is inside that major group. As an example, if a user
     * has a zh device language, the app will also enable zh-Hans and zh-Hant.
     *
     * If the user have already changed the enabledLanguages preference value once,
     * the new languages will not be added to respect the user enabled choices.
     */
    private fun enableAdditionalSubLanguages(extensions: List<Extension.Available>) {
        if (subLanguagesEnabledOnFirstRun || extensions.isEmpty()) {
            return
        }

        // Use the source lang as some aren't present on the extension level.
        val availableLanguages = extensions
            .flatMap(Extension.Available::sources)
            .distinctBy(Extension.Available.Source::lang)
            .map(Extension.Available.Source::lang)

        val deviceLanguage = Locale.getDefault().language
        val defaultLanguages = preferences.enabledLanguages.defaultValue()
        val languagesToEnable = availableLanguages.filter {
            it != deviceLanguage && it.startsWith(deviceLanguage)
        }

        preferences.enabledLanguages.set(defaultLanguages + languagesToEnable)
        subLanguagesEnabledOnFirstRun = true
    }

    /**
     * Returns a flow of the installation process for the given extension. It will complete
     * once the extension is installed or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The extension to be installed.
     */
    fun installExtension(extension: Extension.Available): Flow<InstallStep> {
        return installExtension(extension, ExtensionInstallOperation.NewInstall.routing())
    }

    /**
     * Returns a flow of the installation process for the given extension. It will complete
     * once the extension is updated or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The extension to be updated.
     */
    fun updateExtension(extension: Extension.Installed): Flow<InstallStep> {
        val update = extension.findUpdate(availableExtensionListFlow.value, kinds) ?: return emptyFlow()
        return installExtension(update, ExtensionInstallOperation.ManualUpdate(extension).routing())
    }

    /** Installs the store's current file over a damaged one; the listing it came from, whatever its version. */
    fun reinstallExtension(extension: Extension.Installed): Flow<InstallStep> {
        val listing = extension.findListing(availableExtensionListFlow.value, kinds) ?: return emptyFlow()
        return installExtension(listing, ExtensionInstallOperation.ManualUpdate(extension).routing())
    }

    private fun installExtension(
        extension: Extension.Available,
        routing: ExtensionInstallRouting,
    ): Flow<InstallStep> {
        return installer.downloadAndInstall(
            extension,
            routing.userActionBehavior,
            routing.installRoute,
        )
    }

    fun cancelInstallUpdateExtension(extension: Extension) {
        installer.clearInstallStep(extension.pkgName)
        installer.cancelInstall(extension.pkgName)
    }

    fun showInstallPrompt(extension: Extension) {
        installer.showInstallPrompt(extension.pkgName)
    }

    /**
     * Sets to "installing" status of an extension installation.
     *
     * @param downloadId The id of the download.
     */
    fun setInstalling(downloadId: Long) {
        installer.updateInstallStep(downloadId, InstallStep.Installing)
    }

    fun updateInstallStep(downloadId: Long, step: InstallStep) {
        installer.updateInstallStep(downloadId, step)
    }

    fun installSteps() = installer.installSteps

    /**
     * Uninstalls the extension that matches the given package name.
     *
     * @param extension The extension to uninstall.
     */
    fun uninstallExtension(extension: Extension.Installed) {
        installer.clearInstallStep(extension.pkgName)
        installer.uninstallApk(extension.pkgName)
    }

    /**
     * Makes [extension]'s sources read their settings again after they changed behind their backs. An apk's sources
     * can't: what they copied when they loaded stays until the app restarts.
     */
    fun reloadSettings(extension: Extension.Loaded) {
        if (extension.form !is InstalledForm.File) return
        (kinds.ofProvider(extension.providerKind) as FileExtensionKind).reloadSettings(extension.sources)
    }

    /** Makes the extension [pkgName] provide the source under [sourceKey] instead of the one providing it now. */
    fun chooseSourceProvider(pkgName: String, sourceKey: Long) {
        scope.launch {
            loadMutex.withLock {
                val extension = claimingExtensions[pkgName] ?: return@withLock
                sourceClaims.choose(extension, sourceKey)
                publishExtensions()
            }
        }
    }

    /**
     * Adds the given extension to the list of trusted extensions. It also loads in background the
     * now trusted extensions.
     *
     * @param extension the extension to trust
     */
    fun trust(extension: Extension.NotLoaded) {
        val reason = extension.reason as? Extension.NotLoaded.Reason.Untrusted ?: return
        if (extension.pkgName !in notLoadedExtensionMapFlow.value) return

        // Loading it again is left to the reload triggered by the trust change
        trustedPkgNames += extension.pkgName
        trustExtension.trust(extension.pkgName, extension.versionCode, reason.signatureHash)
    }

    /**
     * Registers the given extension in this and the source managers.
     *
     * @param extension The extension to be registered.
     */
    private suspend fun registerNewExtension(extension: Extension.Loaded) {
        val sourceIds = extension.sources.map { it.id.toString() }.toSet()
        initializeExtensionVisibility(
            key = SourcePreferences.HIDDEN_SOURCES_KEY,
            sourceIds = sourceIds,
        )
        claimingExtensions += extension
        failedExtensions -= extension.pkgName
        publishExtensions()
    }

    /**
     * Registers the given updated extension in this and the source managers previously removing
     * the outdated ones.
     *
     * @param extension The extension to be registered.
     */
    private suspend fun registerUpdatedExtension(extension: Extension.Loaded) {
        val existingExtension = claimingExtensions[extension.pkgName]
        val existingSourceIds = existingExtension?.sources
            ?.map { it.id.toString() }
            ?.toSet()
            .orEmpty()

        val sourceIds = extension.sources.map { it.id.toString() }.toSet()
        initializeExtensionVisibility(
            key = SourcePreferences.HIDDEN_SOURCES_KEY,
            sourceIds = sourceIds - existingSourceIds,
        )
        claimingExtensions += extension
        failedExtensions -= extension.pkgName
        publishExtensions()
    }

    /**
     * Shows a newly installed extension's sources in the open profile and hides them in the others. A source entries
     * already come from was installed before, here or on the device sync or a backup brought them from, so each
     * profile's hidden sources already say what was chosen for it; rewriting them would also reach every synced device.
     */
    private fun initializeExtensionVisibility(key: String, sourceIds: Set<String>) {
        if (sourceIds.isEmpty()) return

        scope.launch {
            val known = sourceRepository.value.getSourcesWithEntries(sourceIds.map(String::toLong))
            val newSourceIds = sourceIds.filterTo(HashSet()) { it.toLong() !in known }
            if (newSourceIds.isEmpty()) return@launch
            val profiles = profileDatabase.getProfiles(includeArchived = true)
            val activeProfileId = profileStore.currentProfileId
            profiles.forEach { profile ->
                profileStore.profileStore(profile.id)
                    .getStringSet(key, emptySet())
                    .getAndSet { hiddenSources ->
                        when {
                            profile.id == activeProfileId -> hiddenSources - newSourceIds
                            profile.id == ProfileConstants.DEFAULT_PROFILE_ID && profiles.size == 1 ->
                                hiddenSources -
                                    newSourceIds
                            else -> hiddenSources + newSourceIds
                        }
                    }
            }
        }
    }

    /**
     * Unregisters the extension in this and the source managers given its package name. Note this
     * method is called for every uninstalled application in the system.
     *
     * @param pkgName The package name of the uninstalled application.
     */
    private suspend fun unregisterExtension(pkgName: String) {
        installer.clearInstallStep(pkgName)
        claimingExtensions -= pkgName
        failedExtensions -= pkgName
        publishExtensions()
    }

    /** Called with [loadMutex] held after every change to the extensions the loader made. */
    private suspend fun publishExtensions() {
        val resolution = sourceClaims.resolve(claimingExtensions.values)
        loadedExtensionMapFlow.value = resolution.loaded
        notLoadedExtensionMapFlow.value = failedExtensions + resolution.conflicted
        val claims = claimingExtensions.values.toList()
        retiredSources.retire(unclaimedSources(publishedClaims, claims))
        publishedClaims = claims
        trustExtension.rememberStoreTrust(claims + failedExtensions.values)
    }

    /** Closes the sources the extensions let go of that the source manager's [handedOut] sources no longer include. */
    fun closeRetiredSources(handedOut: Collection<UnifiedSource>) = retiredSources.closeAllBut(handedOut)

    /**
     * Listener which receives events of the extensions being installed, updated or removed.
     */
    private inner class InstallationListener : ExtensionInstallEventHandling.Listener {

        override suspend fun onExtensionInstalled(extension: Extension.Loaded) = loadMutex.withLock {
            installer.clearFailedInstallStep(extension.pkgName)
            registerNewExtension(extension.withStatus(availableExtensionListFlow.value))
            updatePendingUpdatesCount()
        }

        override suspend fun onExtensionUpdated(extension: Extension.Loaded) = loadMutex.withLock {
            installer.clearFailedInstallStep(extension.pkgName)
            registerUpdatedExtension(extension.withStatus(availableExtensionListFlow.value))
            updatePendingUpdatesCount()
        }

        override suspend fun onExtensionNotLoaded(extension: Extension.NotLoaded) = loadMutex.withLock {
            installer.clearFailedInstallStep(extension.pkgName)
            claimingExtensions -= extension.pkgName
            failedExtensions += extension.withStatus(availableExtensionListFlow.value)
            publishExtensions()
            updatePendingUpdatesCount()
        }

        override suspend fun onPackageUninstalled(pkgName: String) = loadMutex.withLock {
            installer.uninstallPrivateExtension(pkgName)
            unregisterExtension(pkgName)
            updatePendingUpdatesCount()
        }
    }

    /**
     * Derives what the stores and their listings say about every installed extension, loaded or not.
     */
    private suspend fun refreshStatuses() = loadMutex.withLock {
        val availableExtensions = availableExtensionListFlow.value
        claimingExtensions = claimingExtensions.mapValues { (_, extension) ->
            extension.withStatus(availableExtensions)
        }
        failedExtensions = failedExtensions.mapValues { (_, extension) ->
            extension.withStatus(availableExtensions)
        }
        publishExtensions()
        updatePendingUpdatesCount()
    }

    /**
     * Until the lists of all added stores were read, the one listing the extension may be missing, so whether it's
     * obsolete is left as it was.
     */
    private fun Extension.Loaded.withStatus(availableExtensions: List<Extension.Available>): Extension.Loaded {
        val listing = findListing(availableExtensions, kinds)
        return copy(
            hasUpdate = findUpdate(availableExtensions, kinds) != null,
            isObsolete = listing == null && (isObsolete || readEveryListing),
            store = currentStore(availableExtensions, fallback = listing?.store ?: store),
        )
    }

    /** An extension that isn't loaded can still be updated, which is often what gets it loaded again. */
    private fun Extension.NotLoaded.withStatus(availableExtensions: List<Extension.Available>): Extension.NotLoaded {
        val listing = findListing(availableExtensions, kinds)
        return copy(
            hasUpdate = findUpdate(availableExtensions, kinds) != null,
            store = currentStore(availableExtensions, fallback = listing?.store ?: store),
        )
    }

    private suspend fun assignStores(stores: List<ExtensionStore>) {
        this.stores = stores
        refreshStatuses()
    }

    /**
     * Before the stores first load, [fallback] is the best guess.
     */
    private fun Extension.Installed.currentStore(
        availableExtensions: Collection<Extension.Available>,
        fallback: ExtensionStore?,
    ): ExtensionStore? {
        val stores = stores ?: return fallback
        return pickStore(stores, availableExtensions)
    }

    private fun updatePendingUpdatesCount() {
        // Until the extensions are loaded and the listings fetched nothing is known to have an update, so the count
        // kept from last time stays
        if (!isInitialized.value || !hasFetchedListings) return

        val pendingUpdateCount = (loadedExtensionMapFlow.value.values + notLoadedExtensionMapFlow.value.values)
            .count { it.hasUpdate }
        _pendingUpdatesCount.value = pendingUpdateCount
        globalPreferences.extensionUpdatesCount.set(pendingUpdateCount)
        if (pendingUpdateCount == 0) {
            notices.dismissUpdates()
        }
    }

    private operator fun <T : Extension> Map<String, T>.plus(extension: T) = plus(extension.pkgName to extension)

    /**
     * Extensions are loaded in the background, and a state seeded at construction would hand out the empty
     * list from before that finished, so this only starts emitting once it did.
     */
    private fun <T : Extension> StateFlow<Map<String, T>>.mapExtensionsOnceInitialized(): Flow<List<T>> {
        return onStart { isInitialized.first { it } }.map { it.values.toList() }
    }
}
