package app.katari.android.di

import android.content.Context
import app.katari.webpages.host.AndroidHostPages
import app.katari.webpages.host.HostPages
import app.katari.webpages.keeper.WebPageLimits
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.interceptor.WebViewInterceptorMessages
import eu.kanade.tachiyomi.ui.webview.browser.AndroidBrowserView
import eu.kanade.tachiyomi.ui.webview.browser.BrowserView

@BindingContainer
interface WebViewBindings {
    @Binds
    val AndroidBrowserView.browserView: BrowserView

    companion object {
        @Provides
        fun hostPages(
            context: Context,
            network: Lazy<NetworkHelper>,
            messages: WebViewInterceptorMessages,
        ): HostPages = AndroidHostPages(context, { network.value.defaultUserAgentProvider() }, messages)

        // A phone's memory holds three pages of the weight of a browser tab; all of them share one renderer process
        @Provides
        fun webPageLimits(): WebPageLimits = WebPageLimits(perSource = 2, total = 3)
    }
}
