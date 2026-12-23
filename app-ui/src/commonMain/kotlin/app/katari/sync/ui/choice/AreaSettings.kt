package app.katari.sync.ui.choice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import app.katari.profiles.core.ProfileStore
import app.katari.sync.client.setting.scope.PreferenceMark
import app.katari.sync.client.setting.scope.PreferenceScope
import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.ui.arrival.change.named.NamedSetting
import app.katari.ui.di.LocalAppUiGraph
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.settingsScreens
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A synced setting by its name where it is changed, and how it syncs. [place] says where that is: its Settings screen,
 * where the area's settings are on several and this one isn't named after the area, such as "Manga reader" among the
 * Readers, or the place outside Settings, such as "Set in the player"; [group] is the heading it is under on its Settings
 * screen, such as "Cover badges".
 */
internal class AreaSetting(
    val key: String,
    val title: String,
    val place: String?,
    val group: String?,
    val mark: PreferenceMark,
)

/**
 * The settings of [area], each once: as the Settings screens show them, in the screens' order and their rows', then
 * those changed only outside Settings. The screens' rows and the scope tables are the only lists of settings, so a
 * setting added to a screen shows here too.
 */
@Composable
internal fun areaSettings(area: SettingsArea): List<AreaSetting> {
    val onScreens = screenSettings(area)
    return onScreens + settingsElsewhere(area, except = onScreens.mapTo(HashSet()) { it.key })
}

@Composable
private fun screenSettings(area: SettingsArea): List<AreaSetting> {
    val found = shownSettings().mapNotNull { (screenTitle, setting) ->
        // A menu's settings have one row for all of them
        val mark = PreferenceScopes.markOf(setting.key)?.takeIf { it.area == area && it.menu == null }
            ?: return@mapNotNull null
        Triple(screenTitle, setting, mark)
    }.distinctBy { (_, setting) -> setting.key }
    val onSeveralScreens = found.distinctBy { (screenTitle) -> screenTitle }.size > 1
    return found.map { (screenTitle, setting, mark) ->
        val screen = stringResource(screenTitle).takeIf { onSeveralScreens && screenTitle != area.titleRes }
        val title = key(setting.key) { settingName(setting.key) } ?: setting.title
        AreaSetting(setting.key, title, screen, setting.group, mark)
    }
}

/**
 * The settings of [area] but those with a key in [except] that are changed outside Settings ([NamedSetting.place]),
 * place by place. Of a family of settings, such as each source's display mode, it has those this profile set.
 */
@Composable
private fun settingsElsewhere(area: SettingsArea, except: Set<String>): List<AreaSetting> {
    val graph = LocalAppUiGraph.current
    val lookups = graph.changeLookups
    val profileId = graph.profileStore.currentProfileId
    val found = remember(area, except, profileId) {
        val setKeys = graph.profileStore.profileStore(profileId).getAll().keys
        (PreferenceScopes.syncedKeys + setKeys).mapNotNull { key ->
            val mark = PreferenceScopes.markOf(key)
                ?.takeIf { it.area == area && it.menu == null && it.scope != PreferenceScope.DEVICE }
            val named = lookups.namedSetting(key)
            if (mark == null || named?.place == null || key in except || !lookups.offers(key)) return@mapNotNull null
            Triple(key, named, mark)
        }
    }
    return found.map { (key, named, mark) ->
        key(key) {
            AreaSetting(key, named.name(key), named.place?.let { stringResource(it) }, group = null, mark)
        }
    }.sortedWith(compareBy({ it.place }, { it.title }))
}

/**
 * Whether the area has a page listing its settings. Extension settings are each source's own, which no Settings screen
 * lists, so they sync or stay as a whole; an area that follows a data group goes with it.
 */
internal val SettingsArea.hasPage: Boolean
    get() = this in SettingsArea.switchable && this != SettingsArea.EXTENSION_SETTINGS

/**
 * The name the setting [key] has apart from a Settings row: its menu's title, or one of its own ([NamedSetting]), which
 * reads by itself where a row's title needs its page's, such as "Languages"; null for one its row's title names.
 */
@Composable
internal fun settingName(key: String): String? =
    PreferenceScopes.markOf(key)?.menu?.title()
        ?: LocalAppUiGraph.current.changeLookups.namedSetting(key)?.name?.invoke(key)

/** What each of [keys] is called: its name, or the title of the first Settings row that shows it. */
@Composable
internal fun settingTitles(keys: Set<String>): Map<String, String> {
    val shown = shownSettings().reversed().associate { (_, setting) -> setting.key to setting.title }
    return keys.map { key -> key(key) { key to (settingName(key) ?: shown[key]) } }
        .mapNotNull { (key, title) -> title?.let { key to it } }
        .toMap()
}

/** The row that shows each setting on the Settings screens, by its key: the first one that does. */
@Composable
internal fun settingRows(): Map<String, Preference.PreferenceItem<*, *>> =
    shownSettings().reversed().mapNotNull { (_, setting) -> setting.row?.let { setting.key to it } }.toMap()

/** Every row and group of the Settings screens that stores its value in a preference, with its screen's title. */
@Composable
private fun shownSettings(): List<Pair<StringResource, StoredSetting>> {
    val graph = LocalAppUiGraph.current
    val screens = remember(graph) { settingsScreens(graph) }
    return screens.flatMap { screen ->
        val screenTitle = screen.getTitleRes()
        screen.getPreferences().storedSettings(graph.profileStore).map { screenTitle to it }
    }
}

/** A setting a Settings screen shows. [row] is null for one that all the rows of a group set together. */
private class StoredSetting(
    val key: String,
    val title: String,
    val row: Preference.PreferenceItem<*, *>?,
    val group: String?,
)

/** Every row and group that stores its value in a preference, a row with the heading of the group it is in. */
private fun List<Preference>.storedSettings(profileStore: ProfileStore): List<StoredSetting> =
    flatMap { preference ->
        when (preference) {
            is Preference.PreferenceGroup ->
                listOf(preference to null) + preference.preferenceItems.map { it to preference.title }
            is Preference.PreferenceItem<*, *> -> listOf(preference to null)
        }
    }.mapNotNull { (preference, group) ->
        preference.storedPreference?.let {
            StoredSetting(
                key = profileStore.preferenceKey(it),
                title = preference.title,
                row = preference as? Preference.PreferenceItem<*, *>,
                group = group?.takeIf(String::isNotBlank),
            )
        }
    }
