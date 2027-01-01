package eu.kanade.tachiyomi.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.common.CustomPreferences
import app.katari.core.common.HomeScreenTabs
import app.katari.core.common.resolveHomeScreenTab
import app.katari.core.common.toHomeScreenTabs
import app.katari.presentation.kit.pager.ScreenPager
import app.katari.presentation.kit.pager.rememberScreenPagerState
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.profiles.ui.switcher.LocalProfileSwitcher
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.feed.FeedsTab
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.navigation.HomeTabDock
import eu.kanade.tachiyomi.ui.home.navigation.LocalHomeNavigation
import eu.kanade.tachiyomi.ui.home.navigation.content
import eu.kanade.tachiyomi.ui.home.navigation.lastHomeTabByProfile
import eu.kanade.tachiyomi.ui.home.navigation.resolveHomeLaunchTab
import eu.kanade.tachiyomi.ui.home.navigation.unofferedHomeTabs
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.translator.TranslatorTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import cafe.adriel.voyager.navigator.tab.Tab as VoyagerTab

object HomeScreen : Screen() {

    private val librarySearchEvent = Channel<String>()

    // Kept until the home has opened it: a switch to a profile with another theme recreates the Android activity, and
    // with it everything that would be waiting to hand the tab over.
    private val requestedTab = MutableStateFlow<Tab?>(null)

    @Suppress("ConstPropertyName")
    private const val TabNavigatorKey = "HomeTabs"

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val profileStore = remember { graph.profileStore }
        val homeNavigation = LocalHomeNavigation.current
        val tabSettings = homeNavigation.tabSettings
        val activeProfileId = tabSettings.profileId
        val configuredTab = tabSettings.startupTab
        val configuredTabOrder = tabSettings.tabOrder
        val navigationConfiguration = tabSettings.configuration
        val enabledTabs = navigationConfiguration.enabledTabs
        val contentTabs = tabSettings.contentTabs
        val fallbackTab = remember(contentTabs, configuredTabOrder) {
            resolveHomeScreenTab(HomeScreenTabs.Library, contentTabs, configuredTabOrder).content()
        }
        val navigator = LocalNavigator.currentOrThrow
        val profileSwitcher by rememberUpdatedState(LocalProfileSwitcher.current)
        TabNavigator(
            tab = tabSettings.openingTab().content(),
            key = "$TabNavigatorKey:$activeProfileId",
        ) { tabNavigator ->
            val selectedTab = tabNavigator.current.toHomeScreenTab()
            SideEffect {
                homeNavigation.selectedTab = selectedTab
            }
            LaunchedEffect(homeNavigation) {
                snapshotFlow { homeNavigation.requestedTab }
                    .filterNotNull()
                    .collect {
                        homeNavigation.requestedTab = null
                        val destination = it.content()
                        if (tabNavigator.current::class != destination::class) {
                            tabNavigator.current = destination
                        } else {
                            launch { destination.onReselect(navigator) }
                        }
                    }
            }
            val goToFallbackTab = { tabNavigator.current = fallbackTab }

            // Ahead of the tabs, as the handler registered last wins: an open tab's own, such as one ending a
            // selection, comes before leaving the tab
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = tabNavigator.current != fallbackTab,
                onBackCompleted = goToFallbackTab,
            )

            val pager = rememberScreenPagerState(contentTabs, selectedTab)
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                HomeTabDock(selectedTab = pager.markedScreen) {
                    ScreenPager(
                        state = pager,
                        selected = selectedTab,
                        onSwipedTo = {
                            homeNavigation.onSwiped()
                            tabNavigator.current = it.content()
                        },
                        // In a wide window the tabs are beside the page, one above another
                        swipeable = !currentWindowLayout().usesSideNavigation,
                    ) { homeTab, presence ->
                        val tab = homeTab.content()
                        tabNavigator.saveableState(key = "currentTab", tab) {
                            HomeTabPresence(presence) { tab.Content() }
                        }
                    }
                }
            }

            var previousProfileId by rememberSaveable { mutableStateOf<Long?>(null) }

            LaunchedEffect(activeProfileId) {
                val currentProfileId = activeProfileId
                val lastProfileId = previousProfileId
                previousProfileId = currentProfileId

                if (lastProfileId == null || currentProfileId == lastProfileId) {
                    homeNavigation.selectedTabProfileId = currentProfileId
                    return@LaunchedEffect
                }

                val profilePreferences = CustomPreferences(profileStore.profileStore(currentProfileId))
                val profileLaunchTab = resolveHomeLaunchTab(
                    configuredTab = lastHomeTabByProfile[currentProfileId]
                        ?: profilePreferences.homeScreenStartupTab.get(),
                    configuredTabs = profilePreferences.homeScreenTabs.get().toHomeScreenTabs() -
                        graph.unofferedHomeTabs(),
                    tabOrder = profilePreferences.homeScreenTabOrder.get(),
                    showProfilesTab = tabSettings.showProfilesTab,
                ).content()

                // The previous profile's
                pager.forgetScreens()
                if (tabNavigator.current::class != profileLaunchTab::class) {
                    tabNavigator.current = profileLaunchTab
                }
                // Together, so the tab being left is never taken for the new profile's
                homeNavigation.selectedTab = profileLaunchTab.toHomeScreenTab()
                homeNavigation.selectedTabProfileId = currentProfileId
            }

            // Reads the tab when it runs rather than when composed, so a switch's tab change above isn't recorded
            // under the profile that was just left.
            LaunchedEffect(activeProfileId, tabNavigator.current) {
                lastHomeTabByProfile[activeProfileId] = tabNavigator.current.toHomeScreenTab()
            }

            LaunchedEffect(contentTabs, configuredTabOrder) {
                val resolvedCurrentTab = resolveVisibleTab(
                    tabNavigator.current,
                    contentTabs,
                    configuredTabOrder,
                )
                if (resolvedCurrentTab::class != tabNavigator.current::class) {
                    tabNavigator.current = resolvedCurrentTab
                }
                val resolvedStartupTab = resolveHomeScreenTab(configuredTab, contentTabs, configuredTabOrder)
                if (resolvedStartupTab != configuredTab) {
                    tabSettings.preferences.homeScreenStartupTab.set(resolvedStartupTab)
                }
            }

            LaunchedEffect(contentTabs, enabledTabs, configuredTabOrder, fallbackTab) {
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        pager.forgetScreens()
                        if (HomeScreenTabs.Library in contentTabs) {
                            tabNavigator.current = HomeScreenTabs.Library.content()
                            LibraryTab.search(it)
                        } else {
                            goToFallbackTab()
                        }
                    }
                }
                launch {
                    requestedTab.filterNotNull().collect {
                        requestedTab.compareAndSet(it, null)
                        pager.forgetScreens()
                        if (it == Tab.Profiles) {
                            val switcher = profileSwitcher
                            if (switcher != null && switcher.canSwitch) {
                                switcher.open(switcher.dockAnchor)
                            } else {
                                goToFallbackTab()
                            }
                            return@collect
                        }
                        val homeTab = when (it) {
                            Tab.Library -> HomeScreenTabs.Library
                            Tab.Updates -> HomeScreenTabs.Updates
                            Tab.History -> HomeScreenTabs.History
                            is Tab.Browse -> HomeScreenTabs.Browse
                            Tab.Translator -> HomeScreenTabs.Translator
                            Tab.Profiles -> error("Handled above")
                        }
                        val resolvedTab = resolveHomeScreenTab(homeTab, contentTabs, configuredTabOrder).content()
                        tabNavigator.current = resolvedTab

                        if (it is Tab.Browse && resolvedTab::class == BrowseTab::class && it.page != null) {
                            BrowseTab.showPage(it.page)
                        }
                    }
                }
            }
        }
    }

    suspend fun searchLibrary(query: String) {
        librarySearchEvent.send(query)
    }

    /** Shows [tab] now, or once the home is back on top. */
    fun openTab(tab: Tab) {
        requestedTab.value = tab
    }

    private fun resolveVisibleTab(
        tab: VoyagerTab,
        contentTabs: Collection<HomeScreenTabs>,
        tabOrder: Collection<HomeScreenTabs>,
    ): eu.kanade.presentation.util.Tab {
        return resolveHomeScreenTab(tab.toHomeScreenTab(), contentTabs, tabOrder).content()
    }

    private fun VoyagerTab.toHomeScreenTab(): HomeScreenTabs {
        return when (this) {
            is LibraryTab -> HomeScreenTabs.Library
            is UpdatesTab -> HomeScreenTabs.Updates
            is HistoryTab -> HomeScreenTabs.History
            is BrowseTab -> HomeScreenTabs.Browse
            is FeedsTab -> HomeScreenTabs.Feeds
            is MoreTab -> HomeScreenTabs.More
            is TranslatorTab -> HomeScreenTabs.Translator
            else -> HomeScreenTabs.More
        }
    }

    sealed interface Tab {
        data object Library : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val page: BrowseTab.Page? = null) : Tab
        data object Translator : Tab
        data object Profiles : Tab
    }
}
