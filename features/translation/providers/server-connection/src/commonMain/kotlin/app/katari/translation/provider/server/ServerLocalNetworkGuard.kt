package app.katari.translation.provider.server

import app.katari.core.common.network.localnetwork.LocalNetworkPermission
import app.katari.core.platform.PlatformContext
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.network.localnetwork.guardedBy
import okhttp3.OkHttpClient
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/**
 * Applies the platform's permission to reach the local network to a server client, so that a server on the local
 * network fails with the denial worded in the user's language while the permission is withheld.
 */
@Inject
class ServerLocalNetworkGuard(
    private val context: PlatformContext,
    private val permission: LocalNetworkPermission? = null,
) {
    fun guard(client: OkHttpClient): OkHttpClient = if (permission == null) {
        client
    } else {
        client.guardedBy(permission) { host ->
            context.stringResource(MR.strings.local_network_access_denied, host)
        }
    }
}
