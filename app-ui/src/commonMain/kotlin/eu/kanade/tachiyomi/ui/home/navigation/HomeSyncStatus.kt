package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import app.katari.core.common.HomeScreenTabs
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.status.rememberSyncStatusAction
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.setting.SettingsScreen

/**
 * Sync's status icon in the app bar of [destination], or null where it doesn't show there. It shows once per window:
 * a window with the side dock has it at the dock's foot, beside every screen ([rememberDockSyncAction]), and one with
 * the sidebar has sync's headline at the sidebar's foot ([HomeSidebar]); a narrower one in the bars of the
 * destinations sync changes most, and on the tab the home opens on when the home shows none of them, so it is never
 * more than a tap on the dock away. It opens the Sync page over the screen.
 */
@Composable
fun rememberBarSyncAction(destination: HomeScreenTabs, navigator: Navigator): AppBar.Action? {
    if (currentWindowLayout().usesSideNavigation) return null
    val tabSettings = LocalHomeNavigation.current.tabSettings
    val shows = destination in BarDestinations ||
        (destination == tabSettings.launchTab && tabSettings.contentTabs.none { it in BarDestinations })
    return if (shows) {
        rememberSyncStatusAction { navigator.openSync() }
    } else {
        null
    }
}

/** Sync's status icon at the foot of the side dock. */
@Composable
internal fun rememberDockSyncAction(state: HomeNavigationState, navigator: Navigator): AppBar.Action? =
    rememberSyncStatusAction { state.openSettings(SettingsScreen.Destination.Sync, navigator) }

/** Opens the Sync page over the screen on top, unless it is that page. */
internal fun Navigator.openSync() {
    if ((lastItem as? SettingsScreen)?.opensAt(SettingsScreen.Destination.Sync) == true) return
    push(SettingsScreen(SettingsScreen.Destination.Sync))
}

private val BarDestinations = setOf(
    HomeScreenTabs.Library,
    HomeScreenTabs.Updates,
    HomeScreenTabs.History,
    HomeScreenTabs.Statistics,
)
