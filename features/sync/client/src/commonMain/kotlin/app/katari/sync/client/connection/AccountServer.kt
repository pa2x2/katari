package app.katari.sync.client.connection

import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.SyncServerClients
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException

/** The server of the account this device syncs with, for what goes on beside sync runs. */
@Inject
class AccountServer(private val connection: SyncConnection, private val clients: SyncServerClients) {
    /** Null while the device has no token to call with, which a sync run tells. */
    suspend fun client(): SyncServerClient? {
        val server = connection.state().server ?: return null
        val token = try {
            connection.token()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Can't read the sync device token now" }
            null
        }
        return token?.let { clients.of(server, it) }
    }
}
