package app.katari.webview.engine.page

import app.katari.core.common.web.WebOriginRules
import okhttp3.HttpUrl

/** The headers every page sends to the sites they were added for. Read on Chromium's threads. */
class OriginHeaders {
    @Volatile
    private var headers = emptyList<Header>()

    @Synchronized
    fun add(name: String, value: String, origins: WebOriginRules) {
        headers = headers + Header(name, value, origins)
    }

    @Synchronized
    fun clear(name: String, value: String) {
        headers = headers.filterNot { it.name.equals(name, ignoreCase = true) && it.value == value }
    }

    fun forSite(url: HttpUrl): Map<String, String> = headers.filter { it.origins.allow(url) }
        .groupBy({ it.name.lowercase() }, { it.value })
        .mapValues { (_, values) -> values.joinToString(", ") }

    private class Header(val name: String, val value: String, val origins: WebOriginRules)
}
