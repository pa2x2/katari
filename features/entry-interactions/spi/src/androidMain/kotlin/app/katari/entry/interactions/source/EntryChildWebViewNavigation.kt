package app.katari.entry.interactions.source

import android.content.Context
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph

/** The child web-view actions of a reader or player activity, whose web view opens as an activity over it. */
fun Context.entryChildWebViewActions(): EntryChildWebViewActions {
    val graph = metroGraph<EntryInteractionActivityGraph>()
    val webView = graph.entryWebViewDestination
    return EntryChildWebViewActions(
        linkOpener = graph.linkOpener,
        linkSharing = graph.linkSharing,
        openWebView = if (webView.isAvailable) {
            { url, title, sourceId -> webView.open(this, url, title, sourceId) }
        } else {
            null
        },
    )
}
