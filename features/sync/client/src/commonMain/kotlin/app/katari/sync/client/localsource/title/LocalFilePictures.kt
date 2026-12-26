package app.katari.sync.client.localsource.title

import app.katari.sync.client.connection.AccountServer
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.protocol.file.FileCategory
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException

/**
 * Lets image loaders show pictures of local titles that are only on the server. They know a picture by its address, so
 * that is made of its content alone: it stays known when the server moves, and a changed one is loaded again.
 */
@Inject
@SingleIn(AppScope::class)
class LocalFilePictures(private val server: AccountServer, private val clients: SyncServerClients) {
    val client: OkHttpClient by lazy {
        clients.loadingFiles { request ->
            // An image loader's thread waits here, as it would for the picture
            val client = runBlocking { server.client() } ?: throw IOException("This device has no sync server now")
            client.fileRequest(FileCategory.LOCAL_TITLE, sha256 = request.url.pathSegments.last())
        }
    }

    fun address(sha256: String): String = "$BASE$sha256"

    private companion object {
        // No server has a name that ends so
        const val BASE = "https://local-title.invalid/"
    }
}
