package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.fastForEach
import app.katari.core.common.HomeScreenTabs
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.Sidebar
import app.katari.presentation.kit.navigation.SidebarFootButton
import app.katari.presentation.kit.navigation.SidebarItem
import app.katari.presentation.kit.navigation.SidebarScope
import app.katari.presentation.kit.navigation.SidebarSectionLabel
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import app.katari.profiles.ui.components.ProfileAvatar
import app.katari.profiles.ui.switcher.LocalProfileSwitcher
import app.katari.sync.ui.status.SyncHeadline
import app.katari.sync.ui.status.icon
import app.katari.sync.ui.status.rememberSyncHeadline
import app.katari.sync.ui.status.syncHeadlineText
import app.katari.sync.ui.status.tone
import app.katari.ui.di.LocalAppUiGraph
import app.katari.ui.resources.Res
import app.katari.ui.resources.ic_katari
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.browse.feed.sidebar.FeedSidebarItems
import eu.kanade.tachiyomi.ui.queues.QueuesState
import eu.kanade.tachiyomi.ui.queues.queuesState
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The home destinations as a [Sidebar] beside every screen of a wide window: the enabled home tabs, with the feeds
 * under Feeds, then the pages a phone keeps in More under its name (a page enabled as a tab is listed with the tabs
 * instead), and the active profile at the foot with sync's headline, opening the menu that holds the rest of More ([HomeSidebarMenu]).
 */
@Composable
internal fun HomeSidebar(state: HomeNavigationState, navigator: Navigator) {
    val tabs = state.sidebarTabs
    val pages = MorePage.entries.filter { it.tab == null || it.tab !in tabs }
    val top = navigator.lastItem
    val openPage = pages.firstOrNull { it.isOpen(top) }
    val markedTab = state.markedTab(navigator).takeIf { openPage == null }
    Sidebar(
        title = stringResource(MR.strings.app_name),
        logo = painterResource(Res.drawable.ic_katari),
        foot = { HomeSidebarFoot(state, navigator) },
    ) {
        tabs.fastForEach { tab ->
            key(tab) {
                val badge = rememberHomeTabBadge(tab)
                val destination: @Composable (Boolean) -> Unit = { selected ->
                    SidebarItem(
                        selected = selected,
                        onClick = { state.open(tab, navigator) },
                        label = homeNavigationTitle(tab),
                        icon = { HomeNavigationIcon(tab, selected = selected, showBadge = false) },
                        modifier = Modifier.testTag(tab.testTag),
                        trailing = badge?.let { { HomeTabBadgeContent(it) } },
                    )
                }
                if (tab == HomeScreenTabs.Feeds) {
                    FeedSidebarItems(
                        open = tab == markedTab,
                        onOpen = { state.open(tab, navigator) },
                        destination = destination,
                    )
                } else {
                    destination(tab == markedTab)
                }
            }
        }
        if (pages.isNotEmpty()) SidebarSectionLabel(stringResource(MR.strings.label_more))
        pages.fastForEach { page ->
            key(page) {
                SidebarItem(
                    selected = page == openPage,
                    onClick = { state.openPage(page, navigator) },
                    label = stringResource(page.title),
                    icon = { Icon(imageVector = page.icon, contentDescription = null) },
                    trailing = when (page) {
                        MorePage.Queues -> rememberQueuesMark()
                        MorePage.Statistics -> rememberHomeTabBadge(HomeScreenTabs.Statistics)
                            ?.let { { HomeTabBadgeContent(it) } }
                        else -> null
                    },
                )
            }
        }
    }
}

/**
 * The queues' mark at the end of the Queues row: how many wait while they run, and that they're paused with how many
 * while they're paused.
 */
@Composable
private fun rememberQueuesMark(): (@Composable () -> Unit)? {
    val graph = LocalAppUiGraph.current
    val queue by produceState<QueuesState>(QueuesState.Empty, graph) {
        queuesState(graph.entryDownloadRuntimeFeature, graph.chapterWorkPresentations).collectLatest { value = it }
    }
    return when (val current = queue) {
        QueuesState.Empty -> null
        is QueuesState.Running -> {
            {
                val description = pluralStringResource(
                    MR.plurals.queues_remaining,
                    count = current.pending,
                    current.pending,
                )
                NotificationBadge(
                    modifier = Modifier.semantics { contentDescription = description },
                    count = current.pending,
                )
            }
        }
        is QueuesState.Paused -> {
            {
                Text(
                    text = stringResource(MR.strings.home_sidebar_queues_paused, current.pending),
                    role = TextRole.Caption,
                    tone = ContentTone.Secondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The active profile at the sidebar's foot, with one profile too, and sync's headline under it in its tone while sync
 * is set up; it opens [HomeSidebarMenu].
 */
@Composable
private fun SidebarScope.HomeSidebarFoot(state: HomeNavigationState, navigator: Navigator) {
    val switcher = LocalProfileSwitcher.current ?: return
    val headline = rememberSyncHeadline()?.takeUnless { it == SyncHeadline.NotSetUp || it is SyncHeadline.NotSyncing }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    SidebarFootButton(
        title = switcher.activeProfile.name,
        onClick = { menuOpen = true },
        avatar = { ProfileAvatar(colorSeed = switcher.activeProfile.colorSeed, size = AvatarSize.Bar) },
        // The switcher opened as a destination, such as by a shortcut, opens beside the profile it changes
        modifier = Modifier.popoverAnchor(switcher.dockAnchor),
        onClickLabel = stringResource(MR.strings.sidebar_open_profile_menu),
        status = headline?.let { syncHeadlineText(it) },
        statusIcon = headline?.icon(),
        statusTone = headline?.tone()?.takeUnless { it == ContentTone.Inherit } ?: ContentTone.Secondary,
        menu = {
            HomeSidebarMenu(
                switcher = switcher,
                state = state,
                navigator = navigator,
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            )
        },
    )
}
