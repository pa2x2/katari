package app.katari.android.network

import android.net.NetworkCapabilities
import android.net.NetworkRequest

/**
 * What work the user limited to Wi-Fi may use. A cable counts, since the limit is there to spare mobile data and a TV
 * on a cable may have no Wi-Fi to wait for.
 */
private val WIFI_TRANSPORTS = intArrayOf(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_ETHERNET)

internal val NetworkCapabilities.countsAsWifi: Boolean
    get() = WIFI_TRANSPORTS.any(::hasTransport)

/** Asks for a network that [countsAsWifi]: a request naming several transports takes any one of them. */
internal fun NetworkRequest.Builder.requireWifi() {
    WIFI_TRANSPORTS.forEach(::addTransportType)
}
