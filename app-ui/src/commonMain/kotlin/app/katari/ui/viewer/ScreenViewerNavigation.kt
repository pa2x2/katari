package app.katari.ui.viewer

import app.katari.entry.interactions.viewer.window.ViewerNavigation
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.textrules.BookTextRulesScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import eu.kanade.tachiyomi.ui.main.destination.showRelatedEntry
import eu.kanade.tachiyomi.ui.main.destination.showViewedEntry
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewDestination

/** Where a viewer that is a screen of [navigator] leaves for; [leave] takes it out of the navigation. */
class ScreenViewerNavigation(
    private val navigator: Navigator,
    private val webView: WebViewDestination,
    private val leave: () -> Unit,
) : ViewerNavigation {
    override val webViewAvailable: Boolean get() = webView.isAvailable

    override fun close() = leave()

    override fun openSettings(surfaceId: String, highlight: String?) {
        navigator.push(
            SettingsScreen(
                destination = SettingsScreen.Destination.Readers,
                viewerSettingsSurfaceId = surfaceId,
                viewerSettingsHighlight = highlight,
            ),
        )
    }

    override fun openTextRules() {
        navigator.push(SettingsScreen(BookTextRulesScreen()))
    }

    override fun openExtensions() = navigator.openBrowse(BrowseTab.Page.Extensions)

    override fun openEntry(entryId: Long) {
        leave()
        navigator.showViewedEntry(entryId)
    }

    override fun openRelatedEntry(entryId: Long) {
        leave()
        navigator.showRelatedEntry(entryId)
    }

    override fun openWebView(url: String, title: String?, sourceId: Long?) {
        navigator.push(webView.screen(url, title, sourceId, headers = emptyMap()))
    }
}
