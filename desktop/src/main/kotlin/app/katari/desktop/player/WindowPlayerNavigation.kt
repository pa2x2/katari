package app.katari.desktop.player

import app.katari.entry.interactions.player.AnimePlayerNavigation
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.main.destination.showRelatedEntry
import eu.kanade.tachiyomi.ui.main.destination.showViewedEntry
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where [visit]'s player leaves for: its settings and the web view open over it, as Android's open over the player's
 * activity; the screens that fix a source's problem take its place, as Android's leave the player for the main screen;
 * and picture-in-picture goes through [player].
 */
internal class WindowPlayerNavigation(
    private val player: WindowAnimePlayer,
    private val visit: AnimePlayerVisit,
    private val scope: CoroutineScope,
    private val webViewDestination: WebViewDestination,
) : AnimePlayerNavigation {
    private val navigator get() = visit.navigator

    override val webViewAvailable: Boolean get() = webViewDestination.isAvailable

    override fun close() = player.close(visit)

    override fun openPlayerSettings() {
        navigator.push(
            SettingsScreen(
                destination = SettingsScreen.Destination.Readers,
                viewerSettingsSurfaceId = AnimePlayerPreferences.PROVIDER_ID,
                viewerSettingsHighlight = null,
            ),
        )
    }

    override fun openExtensions() {
        navigator.popUntilRoot()
        scope.launch { HomeScreen.openTab(HomeScreen.Tab.Browse(BrowseTab.Page.Extensions)) }
    }

    override fun openEntry(entryId: Long) {
        leavePlayer()
        navigator.showViewedEntry(entryId)
    }

    override fun openRelatedEntry(entryId: Long) {
        leavePlayer()
        navigator.showRelatedEntry(entryId)
    }

    override fun openSourceSettings(sourceId: Long) {
        leavePlayer()
        navigator.push(SourcePreferencesScreen(sourceId))
    }

    override fun openWebView(url: String, title: String?, sourceId: Long?) {
        navigator.push(webViewDestination.screen(url, title, sourceId, headers = emptyMap()))
    }

    override fun enterPictureInPicture() = player.enterPictureInPicture(visit)

    override fun bringToMainWindow() = player.bringToMainWindow(visit)

    private fun leavePlayer() {
        if (navigator.lastItem === visit.screen) navigator.pop()
    }
}
