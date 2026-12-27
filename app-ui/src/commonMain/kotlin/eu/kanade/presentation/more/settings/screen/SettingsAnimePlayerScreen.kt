package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.entry.interactions.settings.AnimePlayerOrientation
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.animeplayer.DefaultSubtitleLookScreen
import eu.kanade.presentation.more.settings.screen.animeplayer.SettingsAnimeIntroTimesScreen
import eu.kanade.presentation.more.settings.screen.animeplayer.SettingsOnlineSubtitlesScreen
import eu.kanade.presentation.more.settings.screen.animeplayer.animeIntroTimesSummary
import eu.kanade.presentation.more.settings.screen.animeplayer.onlineSubtitlesSummary
import eu.kanade.presentation.more.settings.screen.animeplayer.rememberAnimeIntroTimesSettings
import eu.kanade.presentation.more.settings.widget.ListTypedEntry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

class SettingsAnimePlayerScreen : AppEntryViewerSettingsScreenProjection() {

    override val surfaceId: String = AnimePlayerPreferences.PROVIDER_ID

    override fun newScreen() = SettingsAnimePlayerScreen()

    override fun subScreens(): List<SearchableSettings> =
        listOf(SettingsAnimeIntroTimesScreen(), SettingsOnlineSubtitlesScreen())

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_anime_player

    @Composable
    override fun getSurfacePreferences(): List<Preference> {
        val graph = LocalAppUiGraph.current
        val windowLayout = currentWindowLayout()
        val animePlayerPreferences = surfaceSettings() as AnimePlayerPreferences
        val devicePreferences = graph.animePlayerDevicePreferences
        val engineAddonItems = graph.playerEngineAddon.settingsItems()
        val deviceControls = graph.viewerDeviceControls
        val settingBinder = graph.viewerSettingBinder
        val pictureInPicture = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.autoEnterPictureInPictureSetting).asProfilePreference()
        }
        val seekPreview = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.seekPreviewSetting).asProfilePreference()
        }
        val orientation = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.orientationSetting).asProfilePreference()
        }
        val autoPlayNext = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.autoPlayNextSetting).asProfilePreference()
        }
        val introTimes = rememberAnimeIntroTimesSettings()
        val backgroundPlayback = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.backgroundPlaybackSetting).asProfilePreference()
        }
        val preferredQuality = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.preferredQualityHeightSetting).asProfilePreference()
        }
        val defaultSpeed = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.defaultPlaybackSpeedPercentSetting).asProfilePreference()
        }
        val seekStep = remember(animePlayerPreferences, settingBinder) {
            settingBinder.bind(animePlayerPreferences.seekStepSetting).asProfilePreference()
        }
        val navigator = LocalNavigator.currentOrThrow

        val playback = listOf(
            Preference.PreferenceItem.ListPreference(
                preference = orientation,
                entries = AnimePlayerOrientation.entries.associateWith {
                    when (it) {
                        AnimePlayerOrientation.FOLLOW_VIDEO -> stringResource(MR.strings.anime_orientation_follow_video)
                        AnimePlayerOrientation.LANDSCAPE -> stringResource(MR.strings.rotation_landscape)
                        AnimePlayerOrientation.PORTRAIT -> stringResource(MR.strings.rotation_portrait)
                        AnimePlayerOrientation.SYSTEM -> stringResource(MR.strings.anime_orientation_system)
                    }
                },
                title = stringResource(MR.strings.pref_anime_orientation),
                visible = deviceControls.screenOrientation,
                subtitleProvider = { value, entries ->
                    if (windowLayout.honoursOrientationRequests) {
                        entries[value]
                    } else {
                        "${entries[value]}\n${stringResource(MR.strings.rotation_not_applied)}"
                    }
                },
            ),
            Preference.PreferenceItem.ListPreference(
                preference = preferredQuality,
                entries = AnimePlayerPreferences.PREFERRED_QUALITY_HEIGHT_OPTIONS.associateWith {
                    if (it == 0) stringResource(MR.strings.anime_quality_highest) else "${it}p"
                },
                title = stringResource(MR.strings.pref_anime_preferred_quality),
                subtitle = stringResource(MR.strings.pref_anime_preferred_quality_summary),
            ),
            Preference.PreferenceItem.ListPreference(
                preference = defaultSpeed,
                entries = PlaybackSpeed.PRESETS.associate { it.hundredths to it.label },
                title = stringResource(MR.strings.pref_anime_default_speed),
                subtitleProvider = { value, _ -> PlaybackSpeed(value).label },
                typedEntry = ListTypedEntry(
                    label = stringResource(MR.strings.anime_playback_speed_custom),
                    suffix = "x",
                    text = { PlaybackSpeed(it).number },
                    parse = { PlaybackSpeed.parse(it)?.hundredths },
                    invalid = stringResource(
                        MR.strings.anime_playback_speed_invalid,
                        PlaybackSpeed(PlaybackSpeed.RANGE.first).label,
                        PlaybackSpeed(PlaybackSpeed.RANGE.last).label,
                    ),
                ),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = autoPlayNext,
                title = stringResource(MR.strings.pref_anime_auto_play_next),
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.pref_anime_intro_and_credits),
                subtitle = animeIntroTimesSummary(introTimes),
                opensPage = true,
                onClick = { navigator.push(SettingsAnimeIntroTimesScreen()) },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = backgroundPlayback,
                title = stringResource(MR.strings.pref_anime_background_playback),
                subtitle = stringResource(MR.strings.pref_anime_background_playback_summary),
                visible = deviceControls.backgroundPlayback,
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = pictureInPicture,
                title = stringResource(MR.strings.pref_anime_auto_enter_picture_in_picture),
                visible = deviceControls.pictureInPicture,
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = seekPreview,
                title = stringResource(MR.strings.pref_enable_anime_seek_preview),
                subtitle = stringResource(MR.strings.pref_enable_anime_seek_preview_summary),
            ),
            Preference.PreferenceItem.ListPreference(
                preference = seekStep,
                entries = AnimePlayerPreferences.SEEK_STEP_SECONDS_OPTIONS.associateWith {
                    stringResource(MR.strings.seconds_short, it)
                },
                title = stringResource(MR.strings.pref_anime_seek_step),
                subtitle = stringResource(platformPresentation.seekStepSummary),
            ),
        )

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_playback),
                preferenceItems = playback,
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_subtitles),
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_anime_default_subtitle_look),
                        subtitle = stringResource(MR.strings.pref_anime_default_subtitle_look_summary),
                        storedPreference = animePlayerPreferences.defaultSubtitlePosition,
                        opensPage = true,
                        onClick = { navigator.push(DefaultSubtitleLookScreen()) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_anime_reset_subtitle_look),
                        subtitle = stringResource(MR.strings.pref_anime_reset_subtitle_look_summary),
                        onClick = animePlayerPreferences::resetDefaultSubtitleLook,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.subtitle_search_title),
                        subtitle = onlineSubtitlesSummary(),
                        opensPage = true,
                        onClick = { navigator.push(SettingsOnlineSubtitlesScreen()) },
                    ),
                ),
            ),
            // Brightness belongs to the screen and the room, so every profile shares it and the group has no chip.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_gestures),
                visible = deviceControls.screenBrightness,
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = devicePreferences.rememberBrightness,
                        title = stringResource(MR.strings.pref_anime_remember_brightness),
                        subtitle = platformPresentation.rememberBrightnessSummary?.let { stringResource(it) },
                    ),
                ),
            ),
            // The fault it works around is this device's decoder, so every profile shares it and the group has no chip.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_anime_decoding),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = devicePreferences.hardwareDecoding,
                        title = stringResource(MR.strings.pref_anime_hardware_decoding),
                        subtitle = stringResource(MR.strings.pref_anime_hardware_decoding_summary),
                    ),
                ),
            ),
            // The add-on is installed once for the device, so its group has no profile chip, which moves the screen's
            // chip from its title onto the playback group.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.mpv_addon_section),
                visible = engineAddonItems.isNotEmpty(),
                preferenceItems = engineAddonItems,
            ),
        )
    }
}
