package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.katari.core.common.HomeScreenTabs
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.home.navigation.LocalHomeNavigation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The person's visits to the Feeds tab, by which its feeds know when to load what is new: once a visit. A visit goes on
 * under what they open from a feed, so the feed is as they left it when they come back.
 */
class FeedVisits {
    private var count = 0
    private var appLeft = false

    /** Tells the visit under way from the ones before it; null while the tab isn't visited. */
    val current: StateFlow<Int?>
        field = MutableStateFlow<Int?>(null)

    /** The tab is open; a visit under way goes on. */
    @Synchronized
    fun arrived() {
        if (current.value == null) current.value = ++count
    }

    @Synchronized
    fun left() {
        current.value = null
    }

    // Kept here, as Android can recreate the screen on the way back into the app, such as after a colour scheme change
    @Synchronized
    fun appLeft() {
        appLeft = true
    }

    /** The app is in view, and [atTab] when it shows the tab itself, which is a new visit if the person had left. */
    @Synchronized
    fun appInView(atTab: Boolean) {
        if (appLeft && atTab) current.value = ++count
        appLeft = false
    }
}

/** Tells [visits] when the Feeds tab, whose feeds are [profileId]'s, is opened and left. */
@Composable
internal fun ReportsFeedVisits(visits: FeedVisits, navigator: Navigator, profileId: Long?) {
    val homeNavigation = LocalHomeNavigation.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val graph = LocalAppUiGraph.current
    val presence = remember { graph.appPresence }
    // By where the person is, not by this being composed: a tab being left stays composed while it fades out, and
    // Android recreates the screen of one that isn't
    LaunchedEffect(visits, navigator, homeNavigation, profileId) {
        snapshotFlow { homeNavigation.isAt(HomeScreenTabs.Feeds, profileId, navigator) }.collect { atFeeds ->
            when (atFeeds) {
                true -> visits.arrived()
                false -> visits.left()
                null -> Unit
            }
        }
    }
    DisposableEffect(visits, navigator, homeNavigation, profileId) {
        onDispose { if (homeNavigation.isAt(HomeScreenTabs.Feeds, profileId, navigator) == false) visits.left() }
    }
    LaunchedEffect(visits, navigator, homeNavigation, presence, profileId) {
        presence.isAway.collect { away ->
            if (away) {
                visits.appLeft()
            } else {
                // On Android a chapter opens in an activity over this one; back in the app at the chapter, this isn't
                // started
                val inView = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                visits.appInView(
                    atTab = inView && homeNavigation.isAt(HomeScreenTabs.Feeds, profileId, navigator) == true,
                )
            }
        }
    }
}
