package app.katari.entry.interactions.download

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.NetworkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.storage.service.StorageLocationState
import tachiyomi.domain.storage.service.StorageManager
import kotlin.time.Duration.Companion.seconds

/**
 * Whether queued downloads may go now, or what they wait for: a storage location the app can keep them in, the
 * internet and, while they are limited to Wi-Fi, a network that counts as Wi-Fi. Downloads the user let go over any
 * network ([allowAnyNetwork]) need no Wi-Fi until they leave the queue.
 */
internal class EntryDownloadConditions(
    queue: Flow<List<EntryDownloadQueueGroup>>,
    private val workController: EntryDownloadWorkController,
    downloadPreferences: DownloadPreferences,
    network: NetworkConnectivity,
    private val storage: StorageManager,
    scope: CoroutineScope,
) {
    private val anyNetwork = MutableStateFlow<Set<EntryDownloadIdentity>>(emptySet())

    private val pending: Flow<Set<EntryDownloadIdentity>> = queue
        .map { groups -> groups.flatMap(EntryDownloadQueueGroup::items) }
        .onEach { items ->
            val queued = items.mapTo(HashSet(), EntryDownloadQueueItem::identity)
            anyNetwork.update { it intersect queued }
        }
        .map { items ->
            items.filter { it.state != EntryDownloadState.ERROR }
                .mapTo(HashSet(), EntryDownloadQueueItem::identity)
        }

    val permits: Flow<EntryDownloadPermit> = combine(
        pending,
        network.state(),
        downloadPreferences.downloadOnlyOverWifi.changes(),
        anyNetwork,
        storage.locationStates(),
    ) { pending, networkState, requireWifi, anyNetwork, storageState ->
        storageState.wait()?.let { EntryDownloadPermit.Held(EntryDownloadHold(it)) }
            ?: networkState.permit(requireWifi, allowed = anyNetwork intersect pending)
    }
        .distinctUntilChanged()
        .shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    val requested: Flow<Boolean>
        get() = workController.requested

    /**
     * What keeps queued downloads waiting; null while all may go, nothing is left to download or the user stopped them.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val hold: Flow<EntryDownloadHold?> = combine(
        requested,
        pending.map { it.isNotEmpty() },
    ) { requested, hasPending -> requested && hasPending }
        .distinctUntilChanged()
        // Only then are the conditions watched, as asking for the storage location again and again costs battery
        .flatMapLatest { waits ->
            if (waits) permits.map { it.hold } else flowOf(null)
        }
        .distinctUntilChanged()

    fun allowAnyNetwork(items: Collection<EntryDownloadIdentity>) {
        anyNetwork.update { it + items }
    }

    fun forgetStop() = workController.forgetStop()

    /** Whether the storage location can't take downloads, asked of the storage now rather than when it last was. */
    fun isStorageUnusable(): Boolean = storage.locationState().wait() != null

    suspend fun awaitGo(): EntryDownloadPermit.Go {
        while (true) {
            val go = permits.filterIsInstance<EntryDownloadPermit.Go>().first()
            // The permits may be a few seconds behind a storage location that is gone
            if (!isStorageUnusable()) return go
            delay(1.seconds)
        }
    }

    private fun NetworkState.permit(requireWifi: Boolean, allowed: Set<EntryDownloadIdentity>) = when {
        !isOnline -> EntryDownloadPermit.Held(EntryDownloadHold(EntryDownloadWait.Network))
        !requireWifi || countsAsWifi -> EntryDownloadPermit.Go(hold = null)
        allowed.isNotEmpty() -> EntryDownloadPermit.Go(EntryDownloadHold(EntryDownloadWait.Wifi, exempt = allowed))
        else -> EntryDownloadPermit.Held(EntryDownloadHold(EntryDownloadWait.Wifi))
    }

    // Without a picked location there is nothing to wait for to come back, so those downloads fail and say why
    private fun StorageLocationState.wait(): EntryDownloadWait? = when (this) {
        StorageLocationState.Gone -> EntryDownloadWait.StorageGone
        StorageLocationState.ReadOnly -> EntryDownloadWait.StorageReadOnly
        StorageLocationState.NotPicked, StorageLocationState.Ready -> null
    }
}

internal sealed interface EntryDownloadPermit {
    val hold: EntryDownloadHold?

    data class Held(override val hold: EntryDownloadHold) : EntryDownloadPermit

    data class Go(override val hold: EntryDownloadHold?) : EntryDownloadPermit {
        /** The downloads that may go; null for all of them. */
        val only: Set<EntryDownloadIdentity>?
            get() = hold?.exempt
    }
}
