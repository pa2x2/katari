package app.katari.webview.engine.page

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * The headers a page's requests get besides Chromium's own: those its [loads] were started with and those every page
 * sends to a site ([origins]). A redirect keeps a request's headers, so they are gone over at each address it goes to,
 * as Android's web view does: a site's headers are only for that site, and a load's end with the first other one, where
 * those they took the place of, such as the page's user agent, return.
 *
 * Called on Chromium's threads, with the ids it gives requests, which a redirect keeps.
 */
class AddedHeaders(private val loads: PendingLoads, private val origins: OriginHeaders) {
    private val added = ConcurrentHashMap<Long, Added>()

    /** What the headers of a request to [url] become, given the [headers] it has; null where they stay. */
    fun forRequest(id: Long, url: String, isMainFrame: Boolean, headers: Map<String, String>): Map<String, String>? {
        val address = url.toHttpUrlOrNull()
        val before = added[id]
        val ofLoad = when {
            before == null -> if (isMainFrame) loads.takeHeaders(url).orEmpty() else emptyMap()
            before.loadedFrom.isSameOrigin(address) -> before.ofLoad
            else -> emptyMap()
        }
        val next = headers.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        before?.run {
            (ofSite.keys + this.ofLoad.keys).forEach(next::remove)
            next += replaced
        }
        val replaced = ofLoad.keys.mapNotNull { name -> next[name]?.let { name to it } }.toMap()
        next += ofLoad
        val ofSite = address?.let(origins::forSite).orEmpty().filterKeys { it !in next }
        next += ofSite
        if (before == null && ofLoad.isEmpty() && ofSite.isEmpty()) return null
        added[id] = Added(before?.loadedFrom ?: address, ofLoad, replaced, ofSite)
        return next
    }

    /** The request [id] is over. */
    fun forget(id: Long) {
        added.remove(id)
    }

    private fun HttpUrl?.isSameOrigin(other: HttpUrl?) =
        this != null && other != null && scheme == other.scheme && host == other.host && port == other.port

    private class Added(
        val loadedFrom: HttpUrl?,
        val ofLoad: Map<String, String>,
        /** What the request had under the names of [ofLoad]. */
        val replaced: Map<String, String>,
        val ofSite: Map<String, String>,
    )
}
