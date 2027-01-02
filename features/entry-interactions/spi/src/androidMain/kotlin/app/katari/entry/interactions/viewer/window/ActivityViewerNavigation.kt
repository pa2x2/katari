package app.katari.entry.interactions.viewer.window

import android.app.Activity
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.source.openEntry
import app.katari.entry.interactions.source.openExtensions
import app.katari.entry.interactions.source.openRelatedEntry
import app.katari.entry.viewer.settings.navigation.openBookTextRules
import app.katari.entry.viewer.settings.navigation.openViewerSettings

/**
 * Where the viewer filling [activity] leaves for: the main activity's screens, which end the viewer, and activities that
 * open over it.
 */
internal class ActivityViewerNavigation(private val activity: Activity) : ViewerNavigation {
    private val webView by lazy { activity.metroGraph<EntryInteractionActivityGraph>().entryWebViewDestination }

    override val webViewAvailable: Boolean get() = webView.isAvailable

    override fun close() = activity.finish()

    override fun openSettings(surfaceId: String, highlight: String?) = activity.openViewerSettings(surfaceId, highlight)

    override fun openTextRules() = activity.openBookTextRules()

    override fun openExtensions() = activity.openExtensions()

    override fun openEntry(entryId: Long) = activity.openEntry(entryId)

    override fun openRelatedEntry(entryId: Long) = activity.openRelatedEntry(entryId)

    override fun openWebView(url: String, title: String?, sourceId: Long?) =
        webView.open(activity, url, title, sourceId)
}
