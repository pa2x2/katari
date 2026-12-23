package app.katari.sync.ui.arrival.change.menu

import androidx.compose.runtime.Composable
import app.katari.core.common.CustomPreferences
import app.katari.core.common.HomeScreenTabs
import app.katari.core.common.navigation.HomeNavigationConfiguration
import app.katari.core.common.navigation.resolveHomeNavigationConfiguration
import app.katari.core.common.toHomeScreenTabs
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.arrival.change.ChangePart
import app.katari.sync.ui.arrival.change.ChangedValue
import app.katari.sync.ui.arrival.change.KeyChange
import app.katari.sync.ui.arrival.change.named.orderChanges
import app.katari.sync.ui.arrival.change.setChanges
import app.katari.sync.ui.arrival.change.valueChange
import eu.kanade.tachiyomi.ui.home.navigation.homeNavigationTitle
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The home screen's tabs as the navigation editor arranges them. Saving there writes all of its settings, and until
 * then what the navigation bar holds follows from the others, so they are told together: a tab that was added or
 * removed is told once, and the bar and the order only by the tabs that stayed.
 */
@Composable
internal fun homeScreenTabsChanges(changes: List<KeyChange>, lookups: ChangeLookups): List<ChangePart> {
    val (startup, tabs) = homeTabs(changes, lookups)
    val stayed = tabs.before.enabledTabs intersect tabs.after.enabledTabs.toSet()
    return listOfNotNull(
        valueChange(
            stringResource(MR.strings.home_navigation_startup_tab),
            homeNavigationTitle(startup.before),
            homeNavigationTitle(startup.after),
        ),
    ) + setChanges(
        name = stringResource(MR.strings.pref_home_screen_tabs),
        before = tabs.before.enabledTabs.toSet(),
        after = tabs.after.enabledTabs.toSet(),
        label = { homeNavigationTitle(it) },
    ) + setChanges(
        name = stringResource(MR.strings.sync_setting_navigation_bar),
        before = tabs.before.primaryTabs intersect stayed,
        after = tabs.after.primaryTabs intersect stayed,
        label = { homeNavigationTitle(it) },
    ) + orderChanges(
        name = stringResource(MR.strings.sync_setting_navigation_order),
        before = tabs.before.enabledTabs.filter { it in stayed },
        after = tabs.after.enabledTabs.filter { it in stayed },
        label = { homeNavigationTitle(it) },
    )
}

private data class HomeTabsChange(
    val startup: ChangedValue<HomeScreenTabs>,
    val tabs: ChangedValue<HomeNavigationConfiguration>,
)

private fun homeTabs(changes: List<KeyChange>, lookups: ChangeLookups): HomeTabsChange {
    val current = lookups.profileStore(changes.first().profileId)

    fun <T> changed(preference: (PreferenceStore) -> Preference<T>): ChangedValue<T> =
        changes.firstNotNullOfOrNull { it.of(preference) } ?: preference(current).get().let { ChangedValue(it, it) }

    val enabled = changed { CustomPreferences(it).homeScreenTabs }
    val order = changed { CustomPreferences(it).homeScreenTabOrder }
    val primary = changed { CustomPreferences(it).homeScreenPrimaryTabs }
    return HomeTabsChange(
        startup = changed { CustomPreferences(it).homeScreenStartupTab },
        tabs = ChangedValue(
            before = resolveHomeNavigationConfiguration(
                enabled.before.toHomeScreenTabs(),
                order.before,
                primary.before,
            ),
            after = resolveHomeNavigationConfiguration(enabled.after.toHomeScreenTabs(), order.after, primary.after),
        ),
    )
}
