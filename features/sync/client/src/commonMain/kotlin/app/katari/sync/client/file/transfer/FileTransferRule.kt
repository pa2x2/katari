package app.katari.sync.client.file.transfer

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.sync.client.preference.SyncPreferences
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * When synced files, such as custom covers and fonts, may move (D022): on Wi-Fi, or on any network once the person allows mobile data.
 * Records don't wait for it; only the records naming a file that waits to be uploaded do.
 */
@Inject
class FileTransferRule(
    private val network: NetworkConnectivity,
    private val preferences: SyncPreferences,
) {
    fun allowsNow(): Boolean = preferences.useMobileData.get() || network.current().countsAsWifi

    fun allows(): Flow<Boolean> = combine(network.state(), preferences.useMobileData.changes()) { state, mobile ->
        mobile || state.countsAsWifi
    }

    /** Files of local titles can be gigabytes, so they wait for Wi-Fi whatever the person allows the others. */
    fun allowsLocalTitlesNow(): Boolean = network.current().countsAsWifi

    fun allowsLocalTitles(): Flow<Boolean> = network.state().map { it.countsAsWifi }.distinctUntilChanged()
}
