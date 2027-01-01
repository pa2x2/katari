package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.common.HomeScreenTabs
import app.katari.presentation.kit.layout.ScreenFrame
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.components.TabbedScreenSearch
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.extensionsTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.migrateSourceTab
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.sourcesTab
import eu.kanade.tachiyomi.ui.deeplink.searchScreen
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.rememberBarSyncAction
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

data object BrowseTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 3u,
            title = stringResource(MR.strings.browse),
        )

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalSearchScreen())
    }

    /** What of Browse other screens can open directly, each on the tab at [tabIndex]. */
    enum class Page(internal val tabIndex: Int) {
        Sources(0),

        /** The sheet over the sources in which they are turned on and off. */
        SourceFilters(0),
        Extensions(1),
        Migration(2),
    }

    private val switchToPageChannel = Channel<Page>(1, BufferOverflow.DROP_OLDEST)

    fun showPage(page: Page) {
        switchToPageChannel.trySend(page)
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val extensionsViewModel = metroViewModel<ExtensionsViewModel>()
        var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
        var showSourceFilters by rememberSaveable { mutableStateOf(false) }

        val tabs = persistentListOf(
            sourcesTab(showFilters = showSourceFilters, onShowFiltersChange = { showSourceFilters = it }),
            extensionsTab(extensionsViewModel),
            migrateSourceTab(),
        )
        val state = rememberPagerState { tabs.size }

        TabbedScreen(
            titleRes = MR.strings.browse,
            tabs = tabs,
            state = state,
            search = TabbedScreenSearch(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(MR.strings.action_search_all_sources),
                onSearch = { query ->
                    searchQuery = null
                    navigator.push(searchScreen(query))
                },
            ),
            // Sources and extensions wrap their groups into columns where the window has room
            frame = ScreenFrame.Wide,
            screenActions = listOfNotNull(rememberBarSyncAction(HomeScreenTabs.Browse, navigator)),
        )
        LaunchedEffect(state) {
            switchToPageChannel.receiveAsFlow()
                .collectLatest { page ->
                    state.scrollToPage(page.tabIndex)
                    if (page == Page.SourceFilters) showSourceFilters = true
                }
        }

        val contentReadiness = LocalHomeContentReadiness.current
        LaunchedEffect(Unit) {
            contentReadiness.onContentReady()
        }
    }
}
