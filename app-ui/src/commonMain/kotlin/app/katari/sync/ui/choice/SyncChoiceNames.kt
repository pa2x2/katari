package app.katari.sync.ui.choice

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.CollectionsBookmark
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.icons.materialsymbols.rounded.Extension
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.rounded.History
import app.katari.icons.materialsymbols.rounded.Image
import app.katari.icons.materialsymbols.rounded.Palette
import app.katari.icons.materialsymbols.rounded.PlayCircle
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.RecordVoiceOver
import app.katari.icons.materialsymbols.rounded.Security
import app.katari.icons.materialsymbols.rounded.TextFields
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.rounded.Tune
import app.katari.icons.materialsymbols.rounded.Update
import app.katari.platform.presentation.platformPresentation
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.setting.scope.DeviceBound
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.SettingsArea
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** How What syncs names a data group. */
@Composable
internal fun DataGroup.title(): String = stringResource(
    when (this) {
        DataGroup.HISTORY -> MR.strings.sync_choice_history
        DataGroup.STATISTICS -> MR.strings.label_stats
        DataGroup.TITLE_CHOICES -> MR.strings.sync_choice_title_choices
        DataGroup.EXTENSION_REPOSITORIES -> MR.strings.sync_choice_repositories
        DataGroup.INSTALLED_EXTENSIONS -> MR.strings.installed_extensions
        DataGroup.FONTS -> MR.strings.sync_choice_fonts
        DataGroup.COVERS -> MR.strings.sync_choice_covers
        DataGroup.UPSCALERS -> MR.strings.sync_choice_upscalers
        DataGroup.CATEGORIES -> MR.strings.categories
        DataGroup.LOCAL_SOURCE -> MR.strings.local_source
    },
)

/** What belongs to a data group whose name doesn't tell it. */
internal val DataGroup.summaryRes: StringResource?
    get() = when (this) {
        DataGroup.HISTORY -> MR.strings.sync_choice_history_summary
        DataGroup.STATISTICS -> MR.strings.sync_choice_statistics_summary
        DataGroup.TITLE_CHOICES -> MR.strings.sync_choice_title_choices_summary
        DataGroup.INSTALLED_EXTENSIONS -> MR.strings.sync_choice_installed_extensions_summary
        DataGroup.FONTS -> MR.strings.sync_choice_fonts_summary
        DataGroup.UPSCALERS -> MR.strings.sync_choice_upscalers_summary
        DataGroup.CATEGORIES -> MR.strings.sync_choice_categories_summary
        DataGroup.EXTENSION_REPOSITORIES, DataGroup.COVERS, DataGroup.LOCAL_SOURCE -> null
    }

internal val DataGroup.icon: ImageVector
    get() = when (this) {
        DataGroup.HISTORY -> MaterialSymbols.Rounded.History
        DataGroup.STATISTICS -> MaterialSymbols.Rounded.QueryStats
        DataGroup.TITLE_CHOICES -> MaterialSymbols.Rounded.Tune
        DataGroup.EXTENSION_REPOSITORIES -> MaterialSymbols.Rounded.Extension
        DataGroup.INSTALLED_EXTENSIONS -> MaterialSymbols.Rounded.Devices
        DataGroup.FONTS -> MaterialSymbols.Rounded.TextFields
        DataGroup.COVERS -> MaterialSymbols.Rounded.Image
        DataGroup.UPSCALERS -> MaterialSymbols.Rounded.AutoAwesome
        DataGroup.CATEGORIES -> MaterialSymbols.AutoMirroredRounded.Label
        DataGroup.LOCAL_SOURCE -> MaterialSymbols.Rounded.Folder
    }

/** How What syncs names a Settings area: as Settings names the screen it is, where it is one. */
internal val SettingsArea.titleRes: StringResource
    get() = when (this) {
        SettingsArea.APPEARANCE -> MR.strings.pref_category_appearance
        SettingsArea.LIBRARY -> MR.strings.label_library
        SettingsArea.LIBRARY_UPDATES -> MR.strings.library_updates
        SettingsArea.READERS -> MR.strings.pref_category_readers
        SettingsArea.PLAYERS -> MR.strings.pref_category_players
        SettingsArea.TRANSLATION -> MR.strings.translation_title
        SettingsArea.TEXT_TO_SPEECH -> MR.strings.tts_title
        SettingsArea.BROWSE -> MR.strings.browse
        SettingsArea.SECURITY -> MR.strings.pref_category_security
        SettingsArea.EXTENSION_SETTINGS -> MR.strings.extension_settings
        SettingsArea.STATISTICS -> MR.strings.label_stats
    }

@Composable
internal fun SettingsArea.title(): String = stringResource(titleRes)

/** An area's settings named inside a sentence: "Library settings". */
@Composable
internal fun SettingsArea.settingsTitle(): String = when (this) {
    SettingsArea.EXTENSION_SETTINGS -> title()
    else -> stringResource(MR.strings.sync_choices_area_settings, title())
}

internal val SettingsArea.icon: ImageVector
    get() = when (this) {
        SettingsArea.APPEARANCE -> MaterialSymbols.Rounded.Palette
        SettingsArea.LIBRARY -> MaterialSymbols.Rounded.CollectionsBookmark
        SettingsArea.LIBRARY_UPDATES -> MaterialSymbols.Rounded.Update
        SettingsArea.READERS -> MaterialSymbols.AutoMirroredRounded.ChromeReaderMode
        SettingsArea.PLAYERS -> MaterialSymbols.Rounded.PlayCircle
        SettingsArea.TRANSLATION -> MaterialSymbols.Rounded.Translate
        SettingsArea.TEXT_TO_SPEECH -> MaterialSymbols.Rounded.RecordVoiceOver
        SettingsArea.BROWSE -> MaterialSymbols.Rounded.Explore
        SettingsArea.SECURITY -> MaterialSymbols.Rounded.Security
        SettingsArea.EXTENSION_SETTINGS -> MaterialSymbols.Rounded.Extension
        SettingsArea.STATISTICS -> MaterialSymbols.Rounded.QueryStats
    }

@Composable
internal fun MenuSettings.title(): String = stringResource(
    when (this) {
        MenuSettings.LIBRARY_SORT -> MR.strings.sync_menu_library_sort
        MenuSettings.LIBRARY_FILTERS -> MR.strings.sync_menu_library_filters
        MenuSettings.CHAPTER_LIST_DEFAULTS -> MR.strings.sync_menu_chapter_list_defaults
        MenuSettings.UPDATES_FILTERS -> MR.strings.sync_menu_updates_filters
        MenuSettings.SOURCES -> MR.strings.sync_menu_sources
        MenuSettings.SAVED_FEEDS -> MR.strings.sync_menu_saved_feeds
        MenuSettings.DEFAULT_SUBTITLE_LOOK -> MR.strings.pref_anime_default_subtitle_look
        MenuSettings.HOME_SCREEN_TABS -> MR.strings.pref_home_screen_tabs
        MenuSettings.LONG_PRESS_PRIORITY -> platformPresentation.browseLongPressPriorityLabel
        MenuSettings.SINGLE_TITLES -> MR.strings.single_titles
        MenuSettings.CONTENT_WARNINGS -> MR.strings.pref_allowed_content_warnings
        MenuSettings.MIGRATION_OPTIONS -> MR.strings.migrationConfigScreen_optionsTitle
        MenuSettings.UPCOMING_CATEGORIES -> MR.strings.sync_menu_upcoming_categories
    },
)

/** Where a menu's settings are changed: outside Settings, or the group of the Settings row that opens them. */
@Composable
internal fun MenuSettings.place(): String = stringResource(
    when (this) {
        MenuSettings.LIBRARY_SORT, MenuSettings.LIBRARY_FILTERS -> MR.strings.sync_menu_place_library
        MenuSettings.CHAPTER_LIST_DEFAULTS -> MR.strings.sync_menu_place_chapter_list
        MenuSettings.UPDATES_FILTERS -> MR.strings.sync_menu_place_updates
        MenuSettings.SOURCES -> MR.strings.sync_menu_place_sources
        MenuSettings.SAVED_FEEDS -> MR.strings.sync_menu_place_feeds
        MenuSettings.DEFAULT_SUBTITLE_LOOK -> MR.strings.sync_menu_place_subtitle_look
        MenuSettings.HOME_SCREEN_TABS -> MR.strings.pref_category_home_screen
        MenuSettings.LONG_PRESS_PRIORITY, MenuSettings.SINGLE_TITLES -> MR.strings.pref_behavior
        MenuSettings.CONTENT_WARNINGS -> MR.strings.label_extensions
        MenuSettings.MIGRATION_OPTIONS -> MR.strings.sync_menu_place_migration
        MenuSettings.UPCOMING_CATEGORIES -> MR.strings.sync_menu_place_upcoming
    },
)

/** Why a setting only works on the device it was made on. */
@Composable
internal fun DeviceBound.reason(): String = stringResource(
    when (this) {
        DeviceBound.SYSTEM -> MR.strings.sync_bound_system
        DeviceBound.INSTALLED -> MR.strings.sync_bound_installed
        DeviceBound.SECURITY -> MR.strings.sync_bound_security
        DeviceBound.STORAGE -> MR.strings.sync_bound_storage
        DeviceBound.NETWORK -> MR.strings.sync_bound_network
        DeviceBound.NOTIFICATIONS -> MR.strings.sync_bound_notifications
        DeviceBound.HARDWARE -> MR.strings.sync_bound_hardware
        DeviceBound.DIAGNOSTICS -> MR.strings.sync_bound_diagnostics
        DeviceBound.DOWNLOADS -> MR.strings.sync_bound_downloads
        DeviceBound.SYNC -> MR.strings.sync_bound_sync
        DeviceBound.APP -> MR.strings.sync_bound_app
    },
)

/** How a switch that syncs what this device otherwise keeps reads under its title. */
@Composable
internal fun syncedSummary(on: Boolean): String =
    stringResource(if (on) MR.strings.sync_choice_synced else MR.strings.sync_choice_off)

/** How a setting's sync state reads under its title. */
@Composable
internal fun SettingSyncState.summary(): String = when (this) {
    is SettingSyncState.Switch -> stringResource(
        when {
            syncedByDefault && on -> MR.strings.sync_choice_synced
            syncedByDefault -> MR.strings.sync_choice_off
            on -> MR.strings.sync_choice_device_default_on
            else -> MR.strings.sync_choice_device_default_off
        },
    )
    is SettingSyncState.Menu -> syncedSummary(on)
    is SettingSyncState.AreaOff -> stringResource(MR.strings.sync_setting_area_off, area.title())
    is SettingSyncState.WithData -> stringResource(
        if (synced) MR.strings.sync_setting_with_data else MR.strings.sync_setting_with_data_off,
        group.title(),
    )
    is SettingSyncState.DeviceOnly -> bound.reason()
}
