package app.katari.core.platform.network

import app.katari.core.common.platform.PlatformFacility
import kotlinx.coroutines.flow.Flow

/** The network the device is on, as background work that needs one waits for it. */
@PlatformFacility
interface NetworkConnectivity {
    /** The network now, then each change, for as long as it is collected. */
    fun state(): Flow<NetworkState>

    /**
     * Each time the device may have moved to another network, such as from one Wi-Fi to another, which [state] doesn't
     * tell when the two are alike: a server only one of them reaches can be tried again. One that comes for nothing
     * is possible.
     */
    fun switches(): Flow<Unit>

    /** The network now, for a caller that can't wait for [state], such as wording an error while it is shown. */
    fun current(): NetworkState

    /**
     * Whether it knows which networks are Wi-Fi. Where it doesn't, [NetworkState.countsAsWifi] is whether the network
     * isn't metered, so a choice of Wi-Fi alone would only repeat the choice of unmetered networks.
     */
    val tellsWifiApart: Boolean
}

/**
 * @property hasNetwork whether the device is on a network at all, whether or not it reaches the internet: a local
 * network or one behind a sign-in page counts. Without one, a host that didn't resolve means the device is offline;
 * with one, the host itself may be wrong or blocked.
 * @property isOnline whether the network reaches the internet, not only a local network or a sign-in page.
 * @property isMetered whether the system says data on it may cost the user, so large transfers nobody waits for
 * should not start on it.
 * @property countsAsWifi whether work the user limited to Wi-Fi may use it: whether it is Wi-Fi or a cable where
 * the platform knows the network's transport, otherwise whether the system doesn't call it metered.
 */
data class NetworkState(
    val hasNetwork: Boolean,
    val isOnline: Boolean,
    val isMetered: Boolean,
    val countsAsWifi: Boolean,
)
