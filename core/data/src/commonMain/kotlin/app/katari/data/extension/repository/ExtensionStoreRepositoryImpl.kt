package app.katari.data.extension.repository

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.data.extension.service.ExtensionStoreService
import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.ExtensionStoreFormat
import app.katari.domain.extension.model.StoreListings
import app.katari.domain.extension.repository.ExtensionStoreRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.supervisorScope
import logcat.LogPriority
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.subscribeToList
import tachiyomi.data.subscribeToOne
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@Inject
@SingleIn(AppScope::class)
class ExtensionStoreRepositoryImpl(
    private val service: ExtensionStoreService,
    private val database: Database,
) : ExtensionStoreRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Extension loading, store matching and the store screens all read the stores, so they share one query
    private val stores = database.extension_storeQueries.getAll(::extensionStoreMapper)
        .subscribeToList()
        .resubscribeOnFailure(this@ExtensionStoreRepositoryImpl) {
            emit(emptyList())
        }
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(
                stopTimeout = 5.seconds,
                replayExpiration = Duration.ZERO,
            ),
            replay = 1,
        )

    override suspend fun fetch(indexUrl: String): Result<ExtensionStore> = service.fetch(indexUrl)

    override suspend fun insert(store: ExtensionStore) {
        upsert(store)
    }

    override suspend fun insertFromPreference(indexUrl: String, name: String) {
        database.extension_storeQueries.upsert(
            indexUrl = indexUrl,
            name = name,
            badgeLabel = name,
            signingKey = ExtensionStore.NO_SIGNING_KEY,
            contactWebsite = indexUrl,
            contactDiscord = null,
            format = ExtensionStoreFormat.V2.key,
            extensionListUrl = null,
            iconUrl = null,
        )
    }

    override suspend fun refreshAll() {
        try {
            // Written together so everything watching the stores sees one change instead of one per store
            val refreshed = stores.first().mapNotNull { store ->
                service.fetch(store.indexUrl)
                    .onFailure {
                        logcat(LogPriority.ERROR, it) {
                            "Failed to refresh extension store '${store.name} (${store.indexUrl})'"
                        }
                    }
                    .getOrNull()
                    ?.takeIf { refreshed ->
                        refreshed.keepsFormatOf(store).also { kept ->
                            if (!kept) {
                                logcat(LogPriority.ERROR) {
                                    "Extension store '${store.name} (${store.indexUrl})' now reads as " +
                                        "${refreshed.format.key} instead of ${store.format.key}; keeping it as it was"
                                }
                            }
                        }
                    }
                    ?.let { store.indexUrl to it }
            }
            database.transaction {
                refreshed.forEach { (indexUrl, store) ->
                    if (!database.extension_storeQueries.contains(indexUrl).awaitAsOne()) {
                        return@forEach
                    }
                    upsert(store)
                    if (indexUrl != store.indexUrl) {
                        database.extension_storeQueries.delete(indexUrl)
                    }
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }

    /**
     * A store keeps the format it was added in, so one that signs its extensions can't turn into one that doesn't, or the
     * other way round, without the user adding it again. A legacy store whose `repo.json` now points to its v2 index
     * moves there, as it always has.
     */
    private fun ExtensionStore.keepsFormatOf(old: ExtensionStore): Boolean {
        return format == old.format || (old.format == ExtensionStoreFormat.LEGACY && format == ExtensionStoreFormat.V2)
    }

    private suspend fun upsert(store: ExtensionStore) {
        database.extension_storeQueries.upsert(
            indexUrl = store.indexUrl,
            name = store.name,
            badgeLabel = store.badgeLabel,
            signingKey = store.signingKey,
            contactWebsite = store.contact.website,
            contactDiscord = store.contact.discord,
            format = store.format.key,
            extensionListUrl = store.extensionListUrl,
            iconUrl = store.iconUrl,
        )
    }

    override suspend fun fetchExtensions(): StoreListings = fetchExtensions(getAll())

    override suspend fun fetchExtensions(stores: List<ExtensionStore>): StoreListings {
        val results = supervisorScope {
            stores.map { store ->
                async {
                    store to service.getExtensions(store).onFailure {
                        this@ExtensionStoreRepositoryImpl.logcat(LogPriority.ERROR, it) {
                            "Failed to fetch extensions for store '${store.name} (${store.indexUrl})'"
                        }
                    }
                }
            }
                .awaitAll()
        }
        return StoreListings(
            available = results.flatMap { (_, listed) -> listed.getOrDefault(emptyList()) },
            unreadable = results.filter { (_, listed) -> listed.isFailure }.map { (store, _) -> store },
        )
    }

    override suspend fun getAll(): List<ExtensionStore> {
        return database.extension_storeQueries.getAll(::extensionStoreMapper).awaitAsList()
    }

    override fun getAllAsFlow(): Flow<List<ExtensionStore>> {
        return stores
    }

    override fun getCountAsFlow(): Flow<Long> {
        return database.extension_storeQueries
            .getCount()
            .subscribeToOne()
    }

    override suspend fun remove(indexUrl: String) {
        database.extension_storeQueries.delete(indexUrl)
    }

    private fun extensionStoreMapper(
        indexUrl: String,
        name: String,
        badgeLabel: String,
        signingKey: String?,
        contactWebsite: String,
        contactDiscord: String?,
        format: String,
        extensionListUrl: String?,
        iconUrl: String?,
    ): ExtensionStore = ExtensionStore(
        indexUrl = indexUrl,
        name = name,
        badgeLabel = badgeLabel,
        signingKey = signingKey,
        contact = ExtensionStore.Contact(
            website = contactWebsite,
            discord = contactDiscord,
        ),
        format = ExtensionStoreFormat(format),
        extensionListUrl = extensionListUrl,
        iconUrl = iconUrl,
    )
}
