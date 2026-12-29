package app.katari.sync.client.server

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.withoutSourceHandling
import kotlinx.coroutines.flow.Flow
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/**
 * Clients for sync servers, on the app's own HTTP client so that its DNS settings, the platform's trusted
 * certificates and Android's local network guard apply to sync too. What the client does for sources is left out:
 * their interceptors (user agent, Cloudflare challenges, logging that would print the token), the cookie jar and the
 * cache, none of which a sync server needs. Redirects aren't followed, since OkHttp would repeat a POST as a GET; a
 * server that redirects is reported as [SyncFailure.NotASyncServer].
 *
 * Most calls carry a few records or less and get short time limits, so a server that takes the connection but never
 * answers is known to be unreachable within seconds. Only the calls that read a page of records, which a small server
 * may take a while to gather and compress for a large account, wait longer; files have no limit on the whole call.
 */
@SingleIn(AppScope::class)
class SyncServerClients internal constructor(base: () -> OkHttpClient) {
    @Inject
    constructor(network: NetworkHelper) : this({ network.client.withoutSourceHandling() })

    private val versions = SpokenVersions()

    private val transports: SyncTransports by lazy {
        val base = base()
        val calls = base.newBuilder()
            .socketFactory(NoDelaySocketFactory(base.socketFactory))
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(CONNECT_TIMEOUT.toJavaDuration())
            .readTimeout(READ_TIMEOUT.toJavaDuration())
            .callTimeout(CALL_TIMEOUT.toJavaDuration())
            .pingInterval(PING_INTERVAL.toJavaDuration())
            .build()
        val pages = calls.newBuilder()
            .readTimeout(PAGE_READ_TIMEOUT.toJavaDuration())
            .callTimeout(PAGE_CALL_TIMEOUT.toJavaDuration())
            .build()
        SyncTransports(calls = calls, pages = pages, files = pages.newBuilder().callTimeout(Duration.ZERO).build())
    }

    /** A client that loads files for others, such as image loaders, asking what [resolve] makes of each request. */
    fun loadingFiles(resolve: (Request) -> Request): OkHttpClient = transports.files.newBuilder()
        .addInterceptor { chain -> chain.proceed(resolve(chain.request())) }
        .build()

    fun of(server: HttpUrl, token: String? = null): SyncServerClient =
        SyncServerClient(transports, versions, server, token)

    /** Whether [server] is too old for some of what this app syncs, which waits here until it is updated. */
    fun isBehind(server: HttpUrl): Flow<Boolean> = versions.isBehind(server)

    private companion object {
        val CONNECT_TIMEOUT = 10.seconds
        val READ_TIMEOUT = 15.seconds
        val CALL_TIMEOUT = 30.seconds

        // A page of a large account can take a while for a small server to read and compress.
        val PAGE_READ_TIMEOUT = 60.seconds
        val PAGE_CALL_TIMEOUT = 2.seconds * 60

        // Under the idle timeouts of common reverse proxies, as the server's own pings are.
        val PING_INTERVAL = 25.seconds
    }
}

/** The HTTP clients of [SyncServerClient], one per kind of call, sharing their connections. */
internal class SyncTransports(val calls: OkHttpClient, val pages: OkHttpClient, val files: OkHttpClient)
