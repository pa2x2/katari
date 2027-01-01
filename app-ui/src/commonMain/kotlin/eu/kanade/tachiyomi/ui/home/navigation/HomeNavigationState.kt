package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.katari.core.common.HomeScreenTabs
import app.katari.core.common.navigation.HomeNavigationConfiguration
import app.katari.profiles.ui.switcher.ProfileSwitcher
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen

/**
 * Opens the destinations shown beside every screen of a wide window: the home tabs and the pages More lists on a phone.
 * Over the home alone a tab opens in the home, which publishes the tab it shows here and carries out what waits in
 * [requestedTab]. Over any other screen it opens on top as a [HomeTabScreen], as a page does, so going back returns to
 * that screen (see [withPageOnTop]).
 */
@Stable
class HomeNavigationState internal constructor(
    tabSettings: State<HomeTabSettings>,
    profileSwitcher: State<ProfileSwitcher?>,
) {
    internal val tabSettings by tabSettings

    private val profileSwitcher by profileSwitcher

    val configuration: HomeNavigationConfiguration
        get() = tabSettings.configuration

    /**
     * The destinations a sidebar lists as tabs: every enabled one but More, whose pages it lists itself, and Profiles,
     * which its foot holds.
     */
    val sidebarTabs: List<HomeScreenTabs>
        get() = configuration.enabledTabs.filter { it != HomeScreenTabs.More && it != HomeScreenTabs.Profiles }

    /** Null until home is first shown. */
    var selectedTab by mutableStateOf<HomeScreenTabs?>(null)

    /** The profile home picked [selectedTab] for; right after a switch, still the previous one. */
    internal var selectedTabProfileId by mutableStateOf<Long?>(null)

    /** The tab the screen on top is to go to, or to act on when it already shows it. */
    var requestedTab by mutableStateOf<HomeScreenTabs?>(null)

    /** How many destinations were opened, by which a screen shown again tells whether the person went elsewhere. */
    internal var openedDestinations by mutableIntStateOf(0)
        private set

    /** The destination the dock marks as open over [navigator]'s top screen: the tab nearest under it. */
    fun markedTab(navigator: Navigator): HomeScreenTabs =
        if (HomeScreenTabs.Statistics in configuration.enabledTabs && MorePage.Statistics.isOpen(navigator.lastItem)) {
            HomeScreenTabs.Statistics
        } else {
            navigator.items.asReversed().firstNotNullOfOrNull { it.shownTab() } ?: homeTab
        }

    /**
     * Whether the person is at [profileId]'s [tab] rather than at another tab or page. Null while a screen opened from
     * one of them covers it, and until home has picked the profile's tab after a switch.
     */
    internal fun isAt(tab: HomeScreenTabs, profileId: Long?, navigator: Navigator): Boolean? {
        val top = navigator.lastItem
        return when {
            !isPage(top) -> null
            top is HomeScreen && selectedTabProfileId != profileId -> null
            else -> top.shownTab() == tab
        }
    }

    /** Whether [tab] itself is on top, rather than under another screen. */
    internal fun isOpen(tab: HomeScreenTabs, navigator: Navigator): Boolean = when (tab) {
        HomeScreenTabs.Statistics -> MorePage.Statistics.isOpen(navigator.lastItem)
        else -> navigator.lastItem.shownTab() == tab
    }

    /** Opens [tab] as a tap on the dock does; one that is on top already acts on the tap instead. */
    fun open(tab: HomeScreenTabs, navigator: Navigator) {
        when {
            tab == HomeScreenTabs.Profiles -> profileSwitcher?.let { it.open(it.dockAnchor) }
            tab == HomeScreenTabs.Statistics -> openPage(MorePage.Statistics, navigator)
            isOpen(tab, navigator) -> requestedTab = tab
            else -> {
                openedDestinations++
                val stack = navigator.items.withPageOnTop({ HomeTabScreen(tab) }, { it.shownTab() == tab }, ::isPage)
                if (stack.size == 2 && stack.last() is HomeTabScreen) {
                    navigator.popUntilRoot()
                    requestedTab = tab
                } else {
                    navigator.show(stack)
                }
            }
        }
    }

    /** The home went to another of its tabs by a swipe, which opens it as a tap on the dock does. */
    internal fun onSwiped() {
        openedDestinations++
    }

    internal fun openPage(page: MorePage, navigator: Navigator) = openPage(navigator, page.screen, page.isOpen)

    /** Opens the settings at [destination], one no row of the sidebar opens itself. */
    internal fun openSettings(destination: SettingsScreen.Destination, navigator: Navigator) = openPage(
        navigator = navigator,
        page = { SettingsScreen(destination) },
        isOpen = { (it as? SettingsScreen)?.opensAt(destination) == true },
    )

    private fun openPage(navigator: Navigator, page: () -> Screen, isOpen: (Screen) -> Boolean) {
        if (isOpen(navigator.lastItem)) return
        openedDestinations++
        navigator.show(navigator.items.withPageOnTop(page, isOpen, ::isPage))
    }

    // Before home first shows, the tab it will open on is the one under the screen on top
    private val homeTab: HomeScreenTabs
        get() = selectedTab ?: tabSettings.openingTab()

    private fun Screen.shownTab(): HomeScreenTabs? = when (this) {
        is HomeScreen -> homeTab
        is HomeTabScreen -> tab
        else -> null
    }

    private fun isPage(screen: Screen): Boolean =
        screen.shownTab() != null || MorePage.entries.any { it.isOpen(screen) }

    private fun Navigator.show(stack: List<Screen>) {
        val top = stack.last()
        when {
            items.any { it === top } -> popUntil { it === top }
            stack.dropLast(1) == items -> push(top)
            else -> replaceAll(stack)
        }
    }
}

val LocalHomeNavigation = staticCompositionLocalOf<HomeNavigationState> {
    error("HomeNavigationState is provided by HomeSideNavigationHost")
}
