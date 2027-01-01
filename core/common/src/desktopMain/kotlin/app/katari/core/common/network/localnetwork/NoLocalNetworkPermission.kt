package app.katari.core.common.network.localnetwork

import eu.kanade.tachiyomi.network.localnetwork.LocalNetworkAccess

/** Desktops have no permission for the local network, so the app reaches it as it reaches any other. */
object NoLocalNetworkPermission : LocalNetworkPermission {
    override val isGranted: Boolean = true

    override fun request() = LocalNetworkAccess.requestPermission()
}
