package app.katari.core.common.network.localnetwork

import android.content.Context
import eu.kanade.tachiyomi.network.localnetwork.LocalNetworkAccess

/** Android 17's permission, which [LocalNetworkAccess] has the activity in front ask for. */
class AndroidLocalNetworkPermission(private val context: Context) : LocalNetworkPermission {
    override val isGranted: Boolean
        get() = LocalNetworkAccess.isGranted(context)

    override fun request() = LocalNetworkAccess.requestPermission()
}
