package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.fastForEach
import app.katari.core.common.HomeScreenTabs
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Menu
import app.katari.icons.materialsymbols.rounded.Newsmode
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.roundedfilled.Home
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.BadgedBox
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.DockPlacement
import app.katari.presentation.kit.navigation.DockScope
import app.katari.presentation.kit.navigation.FloatingDock
import app.katari.presentation.kit.navigation.FloatingDockItem
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.ui.components.ProfileAvatar
import app.katari.profiles.ui.switcher.LocalProfileSwitcher
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun HomeNavigationBar(
    primaryTabs: List<HomeScreenTabs>,
    overflowTabs: List<HomeScreenTabs>,
    selectedTab: HomeScreenTabs,
    onClick: (HomeScreenTabs) -> Unit,
    modifier: Modifier = Modifier,
    itemModifier: (HomeScreenTabs) -> Modifier = { Modifier },
    overflowModifier: Modifier = Modifier,
    onOverflowClick: (() -> Unit)? = null,
    startupTab: HomeScreenTabs? = null,
    placement: DockPlacement = DockPlacement.Bottom,
    actions: List<AppBar.Action> = emptyList(),
) {
    var overflowExpanded by rememberSaveable { mutableStateOf(false) }
    val selectedOverflowTab = selectedTab.takeIf { it in overflowTabs }

    FloatingDock(modifier = modifier, placement = placement, actions = actions) {
        primaryTabs.fastForEach { tab ->
            key(tab) {
                HomeNavigationBarItem(
                    tab = tab,
                    selected = tab == selectedTab,
                    onClick = { onClick(tab) },
                    modifier = itemModifier(tab),
                    isStartup = tab == startupTab,
                )
            }
        }
        if (overflowTabs.isNotEmpty()) {
            HomeNavigationOverflowBarItem(
                tabs = overflowTabs,
                selectedTab = selectedTab,
                selectedOverflowTab = selectedOverflowTab,
                expanded = overflowExpanded,
                onExpandedChange = { overflowExpanded = it },
                onClick = onClick,
                modifier = overflowModifier,
                onOverflowClick = onOverflowClick,
            )
        }
    }
}

@Composable
private fun DockScope.HomeNavigationOverflowBarItem(
    tabs: List<HomeScreenTabs>,
    selectedTab: HomeScreenTabs,
    selectedOverflowTab: HomeScreenTabs?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onClick: (HomeScreenTabs) -> Unit,
    modifier: Modifier,
    onOverflowClick: (() -> Unit)?,
) {
    FloatingDockItem(
        selected = selectedOverflowTab != null,
        onClick = { onOverflowClick?.invoke() ?: onExpandedChange(true) },
        label = selectedOverflowTab?.let { homeNavigationTitle(it) } ?: stringResource(MR.strings.action_menu),
        icon = {
            if (rememberAnyHomeTabBadged(tabs)) {
                BadgedBox(badge = { NotificationBadge() }) { HomeNavigationMenuIcon(selectedOverflowTab) }
            } else {
                HomeNavigationMenuIcon(selectedOverflowTab)
            }
        },
        modifier = modifier.testTag(OVERFLOW_TEST_TAG),
        menu = if (onOverflowClick == null) {
            {
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { onExpandedChange(false) },
                ) {
                    HomeNavigationOverflowItems(
                        tabs = tabs,
                        selectedTab = selectedTab,
                        onClick = { tab ->
                            onExpandedChange(false)
                            onClick(tab)
                        },
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun HomeNavigationOverflowItems(
    tabs: List<HomeScreenTabs>,
    selectedTab: HomeScreenTabs,
    onClick: (HomeScreenTabs) -> Unit,
    itemModifier: (HomeScreenTabs) -> Modifier = { Modifier },
    trailingContent: (@Composable BoxScope.(HomeScreenTabs) -> Unit)? = null,
) {
    tabs.fastForEach { tab ->
        key(tab) {
            val selected = tab == selectedTab
            DropdownMenuItem(
                label = homeNavigationTitle(tab),
                onClick = { onClick(tab) },
                modifier = itemModifier(tab).testTag(tab.testTag),
                selected = selected,
                leading = { HomeNavigationIcon(tab, selected = selected) },
                trailing = trailingContent?.let { content ->
                    { Box { content(tab) } }
                },
            )
        }
    }
}

@Composable
fun HomeNavigationIcon(
    tab: HomeScreenTabs,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showBadge: Boolean = true,
) {
    val badge = if (showBadge) rememberHomeTabBadge(tab) else null
    if (badge == null) {
        HomeNavigationBaseIcon(tab, selected, modifier)
        return
    }

    BadgedBox(badge = { HomeTabBadgeContent(badge) }, modifier = modifier) {
        HomeNavigationBaseIcon(tab, selected)
    }
}

@Composable
fun homeNavigationTitle(tab: HomeScreenTabs): String {
    return when (tab) {
        HomeScreenTabs.Library -> stringResource(MR.strings.label_library)
        HomeScreenTabs.Updates -> stringResource(MR.strings.label_recent_updates)
        HomeScreenTabs.History -> stringResource(MR.strings.history)
        HomeScreenTabs.Browse -> stringResource(MR.strings.browse)
        HomeScreenTabs.Feeds -> stringResource(MR.strings.feeds)
        HomeScreenTabs.More -> stringResource(MR.strings.label_more)
        HomeScreenTabs.Profiles ->
            LocalProfileSwitcher.current?.activeProfile?.name
                ?: stringResource(MR.strings.action_switch)
        HomeScreenTabs.Translator -> stringResource(MR.strings.translator_title)
        HomeScreenTabs.Statistics -> stringResource(MR.strings.label_stats)
    }
}

@Composable
private fun DockScope.HomeNavigationBarItem(
    tab: HomeScreenTabs,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isStartup: Boolean = false,
) {
    FloatingDockItem(
        selected = selected,
        onClick = onClick,
        label = homeNavigationTitle(tab),
        icon = {
            Box {
                HomeNavigationIcon(tab, selected = selected)
                if (isStartup) {
                    val startupDescription = stringResource(MR.strings.startup)
                    Badge(
                        icon = MaterialSymbols.RoundedFilled.Home,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = -KatariTheme.spacing.s, y = -KatariTheme.spacing.xs)
                            .semantics { contentDescription = startupDescription },
                        tone = BadgeTone.Tertiary,
                    )
                }
            }
        },
        modifier = modifier.testTag(tab.testTag),
    )
}

/**
 * Names a destination wherever it sits, in the dock, the dock's menu or the sidebar, and whatever its label reads.
 * UI automation, such as the showcase capture scenes, finds destinations by these.
 */
internal val HomeScreenTabs.testTag: String get() = "home_tab_${name.lowercase()}"

private const val OVERFLOW_TEST_TAG = "home_tab_overflow"

@Composable
private fun HomeNavigationMenuIcon(selectedOverflowTab: HomeScreenTabs?) {
    val motion = KatariTheme.motion
    AnimatedContent(
        targetState = selectedOverflowTab,
        transitionSpec = {
            fadeIn(motion.fade()) togetherWith fadeOut(motion.fade()) using SizeTransform { _, _ -> motion.moveSmall() }
        },
        contentAlignment = Alignment.Center,
        label = "homeNavigationMenuIcon",
    ) { activeTab ->
        if (activeTab == null) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Menu,
                contentDescription = stringResource(MR.strings.action_menu),
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeNavigationIcon(
                    tab = activeTab,
                    modifier = Modifier.size(KatariTheme.sizes.iconSmall),
                    selected = true,
                    showBadge = false,
                )
                Icon(
                    imageVector = MaterialSymbols.Rounded.Menu,
                    contentDescription = stringResource(MR.strings.action_menu),
                    modifier = Modifier.size(KatariTheme.sizes.iconSmall),
                )
            }
        }
    }
}

@Composable
private fun HomeNavigationBaseIcon(
    tab: HomeScreenTabs,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    key(tab) {
        val profileSwitcher = LocalProfileSwitcher.current
        if (tab == HomeScreenTabs.Profiles && profileSwitcher != null) {
            ProfileAvatar(
                colorSeed = profileSwitcher.activeProfile.colorSeed,
                size = AvatarSize.Icon,
                modifier = modifier,
            )
        } else if (tab == HomeScreenTabs.Profiles) {
            Icon(
                imageVector = MaterialSymbols.Rounded.AccountCircle,
                contentDescription = stringResource(MR.strings.profiles_switch_summary),
                modifier = modifier,
            )
        } else if (tab == HomeScreenTabs.Feeds) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Newsmode,
                contentDescription = homeNavigationTitle(tab),
                modifier = modifier,
            )
        } else if (tab == HomeScreenTabs.Translator) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Translate,
                contentDescription = homeNavigationTitle(tab),
                modifier = modifier,
            )
        } else if (tab == HomeScreenTabs.Statistics) {
            Icon(
                imageVector = MaterialSymbols.Rounded.QueryStats,
                contentDescription = homeNavigationTitle(tab),
                modifier = modifier,
            )
        } else {
            Icon(
                painter = homeTabPainter(tab, selected),
                contentDescription = homeNavigationTitle(tab),
                modifier = modifier,
            )
        }
    }
}
