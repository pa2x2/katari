package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.input.key.Key
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ShortcutGroup
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.window.currentWindowLayout
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Ctrl+1 to Ctrl+9 open the home destinations in the order the dock shows them, its menu's after its own, or the tabs
 * of the sidebar where it shows, and Ctrl+, opens the settings, from whichever screen is on top of [navigator].
 */
@Composable
internal fun HomeShortcuts(navigator: Navigator, state: HomeNavigationState) {
    val tabs = if (currentWindowLayout().usesSidebar) state.sidebarTabs else state.configuration.enabledTabs
    val destinations = tabs.take(DestinationKeys.size)
    destinations.forEachIndexed { index, tab ->
        key(index) {
            val (key, keyName) = DestinationKeys[index]
            KeyboardShortcutHandler(
                KeyboardShortcut(
                    id = "navigation.destination.$index",
                    label = homeNavigationTitle(tab),
                    keys = listOf(ShortcutKeys.Chord(key, keyName, ctrl = true)),
                    group = ShortcutGroup.Navigation,
                ),
            ) {
                // The dock's tap on the open tab acts on it, such as More opening the settings; a key only goes there
                if (!state.isOpen(tab, navigator)) state.open(tab, navigator)
            }
        }
    }
    KeyboardShortcutHandler(
        KeyboardShortcut(
            id = "navigation.settings",
            label = stringResource(MR.strings.label_settings),
            keys = listOf(ShortcutKeys.Chord(Key.Comma, ",", ctrl = true)),
            group = ShortcutGroup.Navigation,
        ),
    ) {
        // The settings may be open at a page the sidebar lists on its own, such as Data and storage
        if (navigator.lastItem !is SettingsScreen) state.openPage(MorePage.Settings, navigator)
    }
}

private val DestinationKeys = listOf(
    Key.One to "1",
    Key.Two to "2",
    Key.Three to "3",
    Key.Four to "4",
    Key.Five to "5",
    Key.Six to "6",
    Key.Seven to "7",
    Key.Eight to "8",
    Key.Nine to "9",
)
