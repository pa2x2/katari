package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import app.katari.core.common.HomeScreenTabs
import app.katari.telemetry.NamedScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * A home tab opened over another screen, such as a series, from the dock beside it. The home itself shows its tabs only
 * while nothing covers it, so opening one there would close that screen.
 */
internal class HomeTabScreen(val tab: HomeScreenTabs) : Screen(), NamedScreen {
    override val shownScreenName get() = tab.name

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val homeNavigation = LocalHomeNavigation.current
        val content = tab.content()
        LaunchedEffect(homeNavigation) {
            snapshotFlow { homeNavigation.requestedTab?.takeIf { it == tab } }
                .filterNotNull()
                .collect {
                    homeNavigation.requestedTab = null
                    launch { content.onReselect(navigator) }
                }
        }
        HomeTabDock(selectedTab = tab) { content.Content() }
    }
}
