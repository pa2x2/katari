package eu.kanade.tachiyomi.source

import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.source.model.SourceDisplayInfo
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.UnifiedStubSource
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.domain.source.service.SourceManager
import java.util.concurrent.ConcurrentHashMap

/** @param localSource makes the local source, which is made again with every change to the loaded extensions. */
@ContributesBinding(AppScope::class)
class DefaultSourceManager(
    private val extensionManager: ExtensionManager,
    private val sourceRepository: StubSourceRepository,
    private val sourceIdentities: SourceIdentityRepository,
    private val scope: CoroutineScope,
    private val downloadMaintenance: Lazy<EntryDownloadMaintenanceFeature>,
    private val localSource: () -> UnifiedSource,
) : SourceManager {

    private val _isInitialized = MutableStateFlow(false)
    override val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val sourcesMap = ConcurrentHashMap<Long, UnifiedSource>()
    private val stubSourcesMap = ConcurrentHashMap<Long, StubSource>()
    private val storedStubsLoaded = CompletableDeferred<Unit>()

    // By local key. A source whose name was never recorded is shown by the ID its extension gives it, which is the same
    // on every device, unlike the local key.
    @Volatile
    private var externalIds: Map<Long, Long> = emptyMap()
    private val identitiesLoaded = CompletableDeferred<Unit>()

    @Volatile
    private var distinguishingStores: Map<Long, String> = emptyMap()

    private val _sources = MutableStateFlow<List<UnifiedSource>>(emptyList())
    override val sources: Flow<List<UnifiedSource>> = _sources.asStateFlow()

    init {
        scope.launch {
            extensionManager.loadedExtensionsFlow
                .collectLatest { extensions ->
                    val extensionSources = mapUnifiedSources(extensions)
                    val localSource = localSource()
                    val allSources = extensionSources + (localSource.id to localSource)

                    distinguishingStores = findDistinguishingStores(extensions)
                    // Replaced in place: a source asked for meanwhile is never missing, only old or new
                    sourcesMap.putAll(allSources)
                    sourcesMap.keys.retainAll(allSources.keys)

                    _sources.value = allSources.values.toList()
                    extensionManager.closeRetiredSources(allSources.values)

                    extensionSources.values.forEach { source ->
                        registerStubSource(source)
                    }

                    // Callers waiting for the sources also expect a missing source to come with its stored name, or
                    // the ID it's shown by without one
                    storedStubsLoaded.await()
                    identitiesLoaded.await()
                    _isInitialized.value = true
                }
        }

        scope.launch {
            sourceRepository.subscribeAll()
                .onCompletion { storedStubsLoaded.complete(Unit) }
                .collectLatest { sources ->
                    sources.forEach {
                        stubSourcesMap[it.id] = it
                    }
                    storedStubsLoaded.complete(Unit)
                }
        }

        scope.launch {
            sourceIdentities.subscribeAll()
                .onCompletion { identitiesLoaded.complete(Unit) }
                .collect { sources ->
                    externalIds = sources.associate { it.localKey to it.identity.externalId }
                    identitiesLoaded.complete(Unit)
                }
        }

        // A stub looked up before the extension repository loaded has no name and would otherwise keep showing its id.
        scope.launch {
            extensionManager.availableExtensionsFlow
                .collect { extensions ->
                    val repositorySources = extensions.flatMap { it.sources }.associateBy { it.id }
                    stubSourcesMap.replaceAll { id, stub ->
                        stub.takeIf { it.name.isNotBlank() } ?: repositorySources[id]?.toStubSource() ?: stub
                    }
                }
        }
    }

    override fun get(sourceKey: Long): UnifiedSource? {
        return sourcesMap[sourceKey]
    }

    override fun getOrStub(sourceKey: Long): UnifiedSource {
        return sourcesMap[sourceKey] ?: UnifiedStubSource(stubSource(sourceKey))
    }

    override fun getAll(): List<UnifiedSource> {
        return sourcesMap.values.toList()
    }

    override fun getStubSources(): List<UnifiedSource> {
        val installedSourceIds = sourcesMap.keys
        return stubSourcesMap.values
            .filterNot { it.id in installedSourceIds }
            .map(::UnifiedStubSource)
    }

    override fun getDisplayInfo(sourceKey: Long): SourceDisplayInfo {
        val source = sourcesMap[sourceKey]
        if (source != null) {
            return SourceDisplayInfo(
                id = source.id,
                ownName = source.name,
                lang = (source as? EntryCatalogueSource)?.lang ?: "",
                isMissing = false,
                hasKnownName = true,
                distinguishingStore = distinguishingStores[source.id],
            )
        }

        val stub = stubSource(sourceKey)
        return SourceDisplayInfo(
            id = stub.id,
            // A key the registry doesn't hold was stored before identities were recorded, when it was the source's ID
            ownName = stub.name.ifBlank { (externalIds[sourceKey] ?: sourceKey).toString() },
            lang = stub.lang,
            isMissing = true,
            hasKnownName = stub.name.isNotBlank(),
        )
    }

    private fun registerStubSource(source: UnifiedSource) {
        scope.launch {
            val stub = StubSource(
                id = source.id,
                lang = (source as? EntryCatalogueSource)?.lang ?: "",
                name = source.name,
            )
            val dbSource = sourceRepository.getStubSource(stub.id)
            if (dbSource == stub) return@launch
            sourceRepository.upsertStubSource(stub.id, stub.lang, stub.name)
            if (dbSource != null) {
                val _ = downloadMaintenance.value.renameSource(UnifiedStubSource(dbSource), UnifiedStubSource(stub))
            }
        }
    }

    /**
     * Stored stubs are loaded as soon as the manager starts, so this misses only for a source never seen before or a
     * lookup in the first moments after startup. Those get a nameless stub right away and the stored or listed name
     * once it's found, rather than blocking the caller on the database.
     */
    private fun stubSource(id: Long): StubSource {
        stubSourcesMap[id]?.let { return it }
        val nameless = StubSource(id = id, lang = "", name = "")
        stubSourcesMap.putIfAbsent(id, nameless)?.let { return it }
        scope.launch {
            stubSourcesMap.replace(id, nameless, createStubSource(id))
        }
        return nameless
    }

    private suspend fun createStubSource(id: Long): StubSource {
        sourceRepository.getStubSource(id)?.let {
            return it
        }
        extensionManager.getSourceData(id)?.let {
            return it
        }
        return StubSource(id = id, lang = "", name = "")
    }
}

// SourceClaims already left every key with one source, the local source's included
private fun mapUnifiedSources(
    extensions: List<Extension.Loaded>,
): Map<Long, UnifiedSource> {
    return extensions.flatMap { it.sources }.associateBy { it.id }
}

/** The stores of the sources that share their name with one from elsewhere, by source key. A sideloaded one has none. */
private fun findDistinguishingStores(extensions: List<Extension.Loaded>): Map<Long, String> {
    return extensions
        .flatMap { extension -> extension.sources.map { it to extension.store?.name } }
        .groupBy { (source, _) -> source.name.lowercase() }
        .values
        .filter { sameName -> sameName.distinctBy { (_, store) -> store }.size > 1 }
        .flatten()
        .mapNotNull { (source, store) -> store?.let { source.id to it } }
        .toMap()
}
