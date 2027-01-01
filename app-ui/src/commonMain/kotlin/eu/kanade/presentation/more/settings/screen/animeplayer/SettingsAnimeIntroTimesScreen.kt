package eu.kanade.presentation.more.settings.screen.animeplayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.entry.interactions.settings.AnimeMarkerSkipMode
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.viewerSurfaceSettings
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** The anime player's page for skipping intros and credits and for the services that find their times online. */
class SettingsAnimeIntroTimesScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_anime_intro_and_credits

    @Composable
    override fun getPreferences(): List<Preference> {
        val settings = rememberAnimeIntroTimesSettings()
        val findsOnline by settings.findOnline.collectAsState()

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_intro_skipping),
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.markerSkip,
                        entries = AnimeMarkerSkipMode.entries.associateWith { markerSkipModeLabel(it) },
                        title = stringResource(MR.strings.anime_marker_skip),
                        subtitle = stringResource(MR.strings.pref_anime_marker_skip_summary),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_intro_times_online),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.findOnline,
                        title = stringResource(MR.strings.pref_anime_find_intro_times_online),
                        subtitle = stringResource(MR.strings.pref_anime_find_intro_times_online_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.fromAniSkip,
                        title = stringResource(MR.strings.intro_times_service_aniskip),
                        subtitle = stringResource(MR.strings.pref_anime_intro_times_aniskip_summary),
                        visible = findsOnline,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.fromTheIntroDb,
                        title = stringResource(MR.strings.intro_times_service_theintrodb),
                        subtitle = stringResource(MR.strings.pref_anime_intro_times_theintrodb_summary),
                        visible = findsOnline,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.fromIntroDb,
                        title = stringResource(MR.strings.intro_times_service_introdb),
                        subtitle = stringResource(MR.strings.pref_anime_intro_times_introdb_summary),
                        visible = findsOnline,
                    ),
                ),
            ),
        )
    }
}

/** The anime player's skip and online-times settings, bound to the profile, for their page and the row opening it. */
internal class AnimeIntroTimesSettings(preferences: AnimePlayerPreferences, binder: ViewerSettingBinder) {
    val markerSkip = binder.bind(preferences.markerSkipSetting).asProfilePreference()
    val findOnline = binder.bind(preferences.findIntroTimesOnlineSetting).asProfilePreference()
    val fromAniSkip = binder.bind(preferences.introTimesFromAniSkipSetting).asProfilePreference()
    val fromTheIntroDb = binder.bind(preferences.introTimesFromTheIntroDbSetting).asProfilePreference()
    val fromIntroDb = binder.bind(preferences.introTimesFromIntroDbSetting).asProfilePreference()
}

@Composable
internal fun rememberAnimeIntroTimesSettings(): AnimeIntroTimesSettings {
    val binder = LocalAppUiGraph.current.viewerSettingBinder
    val preferences = viewerSurfaceSettings(AnimePlayerPreferences.PROVIDER_ID) as AnimePlayerPreferences
    return remember(preferences, binder) { AnimeIntroTimesSettings(preferences, binder) }
}

/**
 * What the row opening the page says: how skipping goes, then the services asked online, such as "Show a button ·
 * AniSkip, IntroDB".
 */
@Composable
internal fun animeIntroTimesSummary(settings: AnimeIntroTimesSettings): String {
    val mode by settings.markerSkip.collectAsState()
    val findsOnline by settings.findOnline.collectAsState()
    val services = listOf(
        settings.fromAniSkip to MR.strings.intro_times_service_aniskip,
        settings.fromTheIntroDb to MR.strings.intro_times_service_theintrodb,
        settings.fromIntroDb to MR.strings.intro_times_service_introdb,
    ).filter { (on, _) -> on.collectAsState().value }.map { (_, name) -> stringResource(name) }
    return listOfNotNull(
        markerSkipModeLabel(mode),
        services.takeIf { findsOnline && it.isNotEmpty() }?.joinToNames(),
    ).joinToLine()
}

/** How the settings name a skip mode, such as "Show a button". */
@Composable
internal fun markerSkipModeLabel(mode: AnimeMarkerSkipMode): String = stringResource(
    when (mode) {
        AnimeMarkerSkipMode.BUTTON -> MR.strings.pref_anime_marker_skip_button
        AnimeMarkerSkipMode.COUNTDOWN -> MR.strings.pref_anime_marker_skip_countdown
        AnimeMarkerSkipMode.AUTOMATIC -> MR.strings.pref_anime_marker_skip_automatic
        AnimeMarkerSkipMode.OFF -> MR.strings.off
    },
)
