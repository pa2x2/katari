package app.katari.core.common.network.localnetwork

import app.katari.core.common.platform.OptionalPlatformFacility

/** The platform's permission to reach devices on the local network. */
@OptionalPlatformFacility
interface LocalNetworkPermission {
    val isGranted: Boolean

    /** Asks the user for the permission, once the app is in front of them. Only called while not [isGranted]. */
    fun request()
}
