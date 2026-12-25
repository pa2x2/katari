package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import app.katari.core.common.HomeScreenTabs
import app.katari.presentation.kit.navigation.DockPlacement
import app.katari.presentation.kit.navigation.DockedScreen
import app.katari.presentation.kit.navigation.FloatingDockHost
import app.katari.presentation.kit.navigation.HideDocks
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.profiles.ui.switcher.LocalProfileSwitcher
import app.katari.ui.telemetry.LocalShownEntryTypes
import app.katari.ui.telemetry.ShownEntryTypes
import app.katari.ui.telemetry.ShownScreenReport
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.DefaultNavigatorScreenTransition
import eu.kanade.tachiyomi.ui.more.OnboardingScreen

/**
 * Shows the screens of [navigator] with the home destinations beside every one of them in a wide window, not only
 * beside the home tabs, so any screen is one tap from them: a floating dock in a Medium window, a [HomeSidebar] from
 * Expanded windows on. Gives every window their keyboard shortcuts (see [HomeShortcuts]). Each screen keeps the dock's
 * room for itself through a transition, see [DockedScreen].
 */
@Composable
fun HomeSideNavigationHost(
    navigator: Navigator,
    modifier: Modifier = Modifier,
) {
    val tabSettings = rememberUpdatedState(rememberHomeTabSettings())
    val currentSwitcher = rememberUpdatedState(LocalProfileSwitcher.current)
    val state = remember(tabSettings, currentSwitcher) { HomeNavigationState(tabSettings, currentSwitcher) }
    val window = currentWindowLayout()
    val configuration = state.configuration
    val selectedTab = state.markedTab(navigator)
    val shownEntryTypes = remember { ShownEntryTypes() }
    CompositionLocalProvider(LocalHomeNavigation provides state, LocalShownEntryTypes provides shownEntryTypes) {
        HomeShortcuts(navigator = navigator, state = state)
        ShownScreenReport(navigator = navigator, entryTypes = shownEntryTypes, homeTab = { state.selectedTab })
        FloatingDockHost(
            dockVisible = window.usesSideNavigation,
            placement = if (window.usesSidebar) DockPlacement.Sidebar else DockPlacement.Side,
            dock = {
                if (window.usesSidebar) {
                    HomeSidebar(state = state, navigator = navigator)
                } else {
                    HomeNavigationBar(
                        primaryTabs = configuration.primaryTabs,
                        overflowTabs = configuration.overflowTabs,
                        selectedTab = selectedTab,
                        onClick = { tab -> state.open(tab, navigator) },
                        placement = DockPlacement.Side,
                        itemModifier = { tab ->
                            // The switcher opened from this destination opens beside it
                            val switcher = currentSwitcher.value
                            if (tab == HomeScreenTabs.Profiles && switcher != null) {
                                Modifier.popoverAnchor(switcher.dockAnchor)
                            } else {
                                Modifier
                            }
                        },
                        actions = listOfNotNull(rememberDockSyncAction(state, navigator)),
                    )
                }
            },
            modifier = modifier,
        ) {
            DefaultNavigatorScreenTransition(navigator = navigator) { screen ->
                DockedScreen(shown = screen.key == navigator.lastItem.key) {
                    // Setup takes the window, and so does every screen it opens, so none offers a way out of it (D108)
                    val belowScreen = navigator.items.takeWhile { it.key != screen.key }
                    HideDocks(hidden = belowScreen.any { it is OnboardingScreen })
                    screen.Content()
                }
            }
        }
    }
}
