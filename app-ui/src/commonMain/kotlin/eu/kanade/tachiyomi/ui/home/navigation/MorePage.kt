package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.core.common.HomeScreenTabs
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Stacks
import app.katari.icons.materialsymbols.rounded.Storage
import cafe.adriel.voyager.core.screen.Screen
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.queues.QueuesScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import tachiyomi.i18n.*

/** The pages More lists on a phone, which a sidebar lists after its tabs. */
internal enum class MorePage(
    val title: StringResource,
    val icon: ImageVector,
    val screen: () -> Screen,
    val isOpen: (Screen) -> Boolean,
    /** The home tab that lists this page instead while it's enabled. */
    val tab: HomeScreenTabs? = null,
) {
    Queues(
        MR.strings.label_queues,
        MaterialSymbols.Rounded.Stacks,
        ::QueuesScreen,
        { it is QueuesScreen },
    ),
    Categories(
        MR.strings.categories,
        MaterialSymbols.AutoMirroredRounded.Label,
        ::CategoryScreen,
        { it is CategoryScreen },
    ),
    Statistics(
        MR.strings.label_stats,
        MaterialSymbols.Rounded.QueryStats,
        ::StatsScreen,
        { it is StatsScreen },
        tab = HomeScreenTabs.Statistics,
    ),
    DataAndStorage(
        MR.strings.label_data_storage,
        MaterialSymbols.Rounded.Storage,
        { SettingsScreen(SettingsScreen.Destination.DataAndStorage) },
        { (it as? SettingsScreen)?.opensAt(SettingsScreen.Destination.DataAndStorage) == true },
    ),
    Settings(
        MR.strings.label_settings,
        MaterialSymbols.Rounded.Settings,
        { SettingsScreen() },
        // The settings opened at one of their pages from elsewhere, such as Sync or About, are still the settings
        { it is SettingsScreen && !it.opensAt(SettingsScreen.Destination.DataAndStorage) },
    ),
}
