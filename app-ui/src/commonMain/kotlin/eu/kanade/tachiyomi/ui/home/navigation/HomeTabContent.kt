package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import app.katari.core.common.HomeScreenTabs
import app.katari.presentation.kit.navigation.FloatingDockHost
import app.katari.presentation.kit.window.currentWindowLayout
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.feed.FeedsTab
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.translator.TranslatorTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab

internal fun HomeScreenTabs.content(): Tab = when (this) {
    HomeScreenTabs.Library -> LibraryTab
    HomeScreenTabs.Updates -> UpdatesTab
    HomeScreenTabs.History -> HistoryTab
    HomeScreenTabs.Browse -> BrowseTab
    HomeScreenTabs.Feeds -> FeedsTab
    HomeScreenTabs.More -> MoreTab
    HomeScreenTabs.Profiles -> error("Profiles is a navigation item, not a content tab")
    HomeScreenTabs.Translator -> TranslatorTab
    HomeScreenTabs.Statistics -> error("Statistics is a navigation shortcut, not a content tab")
}

/**
 * [content], the home tab [selectedTab], with the home destinations in a dock under it. A wide window shows them beside
 * every screen instead, through [HomeSideNavigationHost].
 */
@Composable
internal fun HomeTabDock(selectedTab: HomeScreenTabs, content: @Composable () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val homeNavigation = LocalHomeNavigation.current
    val configuration = homeNavigation.configuration
    FloatingDockHost(
        dockVisible = !currentWindowLayout().usesSideNavigation,
        dock = {
            HomeNavigationBar(
                primaryTabs = configuration.primaryTabs,
                overflowTabs = configuration.overflowTabs,
                selectedTab = selectedTab,
                onClick = { tab -> homeNavigation.open(tab, navigator) },
            )
        },
        content = content,
    )
}
