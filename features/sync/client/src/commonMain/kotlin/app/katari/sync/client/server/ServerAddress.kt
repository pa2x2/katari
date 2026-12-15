package app.katari.sync.client.server

import app.katari.core.common.network.isLocalNetworkHost
import app.katari.core.common.network.isPrivateInTransit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A sync server's address as the person typed it, checked before anything is sent there (D027). A missing scheme
 * means HTTPS, and on a local network plain HTTP after it: a home server often has no certificate, and its
 * address is typed bare. Plain `http://` is accepted only on a local network, and the screen warns when a server is
 * reached that way: on any other network a password and every synced record would cross the internet readable.
 */
sealed interface ServerAddress {
    /**
     * [url] as typed, or over HTTPS when typed without a scheme. [plainHttpFallback] is the same address over plain
     * HTTP, for a local-network address typed without a scheme, to try when no sync server answers at [url].
     */
    data class Accepted(val url: HttpUrl, val plainHttpFallback: HttpUrl?) : ServerAddress

    /** Not an address at all. */
    data object Malformed : ServerAddress

    /** Plain HTTP to a host that isn't on a local network. */
    data object PlainHttpOutsideLocalNetwork : ServerAddress

    companion object {
        fun parse(input: String): ServerAddress {
            val trimmed = input.trim().trimEnd('/')
            if (trimmed.isEmpty()) return Malformed
            val hasScheme = "://" in trimmed
            val url = (if (hasScheme) trimmed else "https://$trimmed").toHttpUrlOrNull() ?: return Malformed
            if (url.query != null || url.fragment != null) return Malformed
            if (!url.isPrivateInTransit) return PlainHttpOutsideLocalNetwork
            val triesHttp = !hasScheme && isLocalNetworkHost(url.host)
            return Accepted(url, plainHttpFallback = if (triesHttp) url.newBuilder().scheme("http").build() else null)
        }
    }
}
