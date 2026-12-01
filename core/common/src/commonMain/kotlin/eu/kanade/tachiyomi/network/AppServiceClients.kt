package eu.kanade.tachiyomi.network

import okhttp3.CookieJar
import okhttp3.EventListener
import okhttp3.OkHttpClient

/**
 * This client without what it does for sources, for the app's own services (a sync server, cloud storage): their
 * interceptors (user agent, Cloudflare challenges, logging that would print a token), the cookie jar and the cache are
 * dropped, while DNS settings, the platform's trusted certificates and Android's local network guard still apply.
 */
fun OkHttpClient.withoutSourceHandling(): OkHttpClient = newBuilder()
    .apply {
        interceptors().clear()
        networkInterceptors().clear()
    }
    .eventListener(EventListener.NONE)
    .cookieJar(CookieJar.NO_COOKIES)
    .cache(null)
    .build()
