package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.viewer.chrome.ui.tap.DISABLED_TAP_ZONES
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.entry.viewer.settings.ui.color.PageFilterChannel
import app.katari.entry.viewer.settings.ui.color.PageFilterColorSlider
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.PageFilterSwatch
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.preferenceHighlight
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat
import tachiyomi.core.common.preference.Preference as CorePreference

class SettingsMangaReaderScreen : AppEntryViewerSettingsScreenProjection() {

    override val surfaceId: String = MangaReaderSettings.PROVIDER_ID

    override fun newScreen() = SettingsMangaReaderScreen()

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_manga_reader

    @Composable
    override fun getSurfacePreferences(): List<Preference> {
        val graph = LocalAppUiGraph.current
        val settings = surfaceSettings() as MangaReaderSettings
        val settingBinder = graph.viewerSettingBinder
        val deviceControls = graph.viewerDeviceControls
        val defaultReadingMode = settings.profilePreference(settingBinder, settings.reading.readingMode)
        val defaultOrientation = settings.profilePreference(settingBinder, settings.reading.orientation)

        return listOf(
            Preference.PreferenceItem.ListPreference(
                preference = defaultReadingMode,
                entries = ReadingMode.choices
                    .associate { it.flagValue to stringResource(it.stringRes) },
                title = stringResource(MR.strings.pref_viewer_type),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = settings.profilePreference(settingBinder, settings.reading.chapterMusic),
                title = stringResource(MR.strings.pref_chapter_music),
                subtitle = stringResource(MR.strings.pref_chapter_music_summary),
            ),
            Preference.PreferenceItem.SliderPreference(
                preference = settings.profilePreference(settingBinder, settings.reading.musicVolume),
                title = stringResource(MR.strings.pref_music_volume),
                valueText = { stringResource(MR.strings.percent, it) },
                valueRange = 0..100 step 5,
            ),
            Preference.PreferenceItem.ListPreference(
                preference = settings.profilePreference(settingBinder, settings.display.doubleTapAnimSpeed),
                entries = mapOf(
                    1 to stringResource(MR.strings.double_tap_anim_speed_0),
                    500 to stringResource(MR.strings.double_tap_anim_speed_normal),
                    250 to stringResource(MR.strings.double_tap_anim_speed_fast),
                ),
                title = stringResource(platformPresentation.pointer.doubleTapAnimationSpeedLabel),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = settings.profilePreference(settingBinder, settings.display.showReadingMode),
                title = stringResource(MR.strings.pref_show_reading_mode),
                subtitle = stringResource(MR.strings.pref_show_reading_mode_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = settings.profilePreference(
                    settingBinder,
                    settings.display.showNavigationOverlayOnStart,
                ),
                title = stringResource(platformPresentation.pointer.showPageZonesOverlayLabel),
                subtitle = stringResource(MR.strings.pref_show_navigation_mode_summary),
            ),
            Preference.PreferenceItem.ListPreference(
                preference = settings.profilePreference(settingBinder, settings.reading.pageTurn),
                entries = PageTurn.entries.associateWith { stringResource(it.titleRes) },
                title = stringResource(MR.strings.pref_page_turn),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = settings.profilePreference(settingBinder, settings.reading.loadAheadOnlyOverWifi),
                title = stringResource(platformPresentation.network.loadAheadOnlyOnUnmeteredLabel),
            ),
            getDisplayGroup(settings, settingBinder, deviceControls, defaultOrientation),
            getReadingGroup(settings, settingBinder),
            getPagedGroup(settings, settingBinder),
            getWebtoonGroup(settings, settingBinder),
            getNavigationGroup(settings, settingBinder, deviceControls),
            getAutoScrollGroup(settings, settingBinder, deviceControls),
            getPageTextGroup(settings, settingBinder),
            getActionsGroup(settings, settingBinder),
        )
    }

    @Composable
    private fun getDisplayGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
        deviceControls: ViewerDeviceControls,
        defaultOrientation: CorePreference<Int>,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = defaultOrientation,
                    entries = ReaderOrientation.choices
                        .associate { it.flagValue to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_rotation_type),
                    visible = deviceControls.screenOrientation,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.readerTheme),
                    entries = mapOf(
                        1 to stringResource(MR.strings.black_background),
                        2 to stringResource(MR.strings.gray_background),
                        0 to stringResource(MR.strings.white_background),
                        3 to stringResource(MR.strings.automatic_background),
                    ),
                    title = stringResource(MR.strings.background_color),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.showStatusBar),
                    title = stringResource(MR.strings.pref_reader_show_status_bar),
                    visible = deviceControls.systemBars,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.showNavigationBar),
                    title = stringResource(MR.strings.pref_reader_show_navigation_bar),
                    visible = deviceControls.systemBars,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.drawUnderCutout),
                    title = stringResource(MR.strings.pref_cutout_short),
                    visible = deviceControls.hasDisplayCutout(),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.keepScreenOn),
                    title = stringResource(MR.strings.pref_keep_screen_on),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.display.showPageNumber),
                    title = stringResource(MR.strings.pref_show_page_number),
                ),
            ) + getColorFilterItems(settings, settingBinder) + listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.colorFilter.grayscale),
                    title = stringResource(MR.strings.pref_grayscale),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.colorFilter.invertedColors),
                    title = stringResource(MR.strings.pref_inverted_colors),
                ),
            ),
        )
    }

    /** The colour filter, and what it mixes while it is on. */
    @Composable
    private fun getColorFilterItems(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): List<Preference.PreferenceItem<out Any, out Any>> {
        val filterPref = settings.profilePreference(settingBinder, settings.colorFilter.colorFilter)
        val colorPref = settings.profilePreference(settingBinder, settings.colorFilter.colorFilterValue)
        val modePref = settings.profilePreference(settingBinder, settings.colorFilter.colorFilterMode)
        val filter by filterPref.collectAsState()
        val color by colorPref.collectAsState()
        val mode by modePref.collectAsState()

        val sliders = PageFilterChannel.entries.map { channel ->
            Preference.PreferenceItem.CustomPreference(
                title = stringResource(channel.title),
                visible = filter,
                storedPreference = colorPref,
            ) {
                PageFilterColorSlider(
                    channel = channel,
                    argb = color,
                    onChange = colorPref::set,
                    setting = colorPref,
                    modifier = Modifier.preferenceHighlight(),
                )
            }
        }
        return listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = filterPref,
                title = stringResource(MR.strings.pref_custom_color_filter),
                preview = if (filter) {
                    { PageFilterSwatch(color, MangaReaderSettings.colorFilterBlendMode(mode)) }
                } else {
                    null
                },
            ),
        ) + sliders + Preference.PreferenceItem.ListPreference(
            preference = modePref,
            entries = MangaReaderSettings.ColorFilterMode
                .mapIndexed { index, (name, _) -> index to stringResource(name) }
                .toMap(),
            title = stringResource(MR.strings.pref_color_filter_mode),
            visible = filter,
        )
    }

    @Composable
    private fun getReadingGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_reading),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.reading.skipRead),
                    title = stringResource(MR.strings.pref_skip_read_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.reading.skipFiltered),
                    title = stringResource(MR.strings.pref_skip_filtered_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.reading.skipDuplicate),
                    title = stringResource(MR.strings.pref_skip_dupe_chapters),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.reading.chapterTransition),
                    entries = ChapterTransitionMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_chapter_transition),
                ),
            ),
        )
    }

    @Composable
    private fun getPagedGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): Preference.PreferenceGroup {
        val navModePref = settings.profilePreference(settingBinder, settings.pager.navigationMode)
        val imageScaleTypePref = settings.profilePreference(settingBinder, settings.pager.imageScaleType)
        val dualPageSplitPref = settings.profilePreference(settingBinder, settings.pager.dualPageSplit)
        val rotateToFitPref = settings.profilePreference(settingBinder, settings.pager.dualPageRotateToFit)

        val navMode by navModePref.collectAsState()
        val imageScaleType by imageScaleTypePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pager_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.pageLayout),
                    entries = ReaderPageLayout.entries.associateWith { stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_reader_pages),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = MangaReaderSettings.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(platformPresentation.pointer.pageZonesLabel),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.navigationInverted),
                    entries = MangaReaderSettings.TappingInvertMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(platformPresentation.pointer.invertPageZonesLabel),
                    visible = navMode != DISABLED_TAP_ZONES,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = imageScaleTypePref,
                    entries = MangaReaderSettings.ImageScaleType.mapValues { stringResource(it.value) },
                    title = stringResource(MR.strings.pref_image_scale_type),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.zoomStart),
                    entries = MangaReaderSettings.ZoomStart.mapValues { stringResource(it.value) },
                    title = stringResource(MR.strings.pref_zoom_start),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.cropBorders),
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.landscapeZoom),
                    title = stringResource(MR.strings.pref_landscape_zoom),
                    visible = imageScaleType == 1,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.navigateToPan),
                    title = stringResource(MR.strings.pref_navigate_pan),
                    visible = navMode != DISABLED_TAP_ZONES,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.pager.dualPageInvert),
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(
                        settingBinder,
                        settings.pager.dualPageRotateToFitInvert,
                    ),
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
            ),
        )
    }

    @Composable
    private fun getWebtoonGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): Preference.PreferenceGroup {
        val numberFormat = remember { NumberFormat.getPercentInstance(formatLocale()) }

        val navModePref = settings.profilePreference(settingBinder, settings.webtoon.navigationMode)
        val dualPageSplitPref = settings.profilePreference(settingBinder, settings.webtoon.dualPageSplit)
        val rotateToFitPref = settings.profilePreference(settingBinder, settings.webtoon.dualPageRotateToFit)
        val webtoonSidePaddingPref =
            settings.profilePreference(settingBinder, settings.webtoon.sidePadding)

        val navMode by navModePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.webtoon_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = MangaReaderSettings.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(platformPresentation.pointer.pageZonesLabel),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.navigationInverted),
                    entries = MangaReaderSettings.TappingInvertMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(platformPresentation.pointer.invertPageZonesLabel),
                    visible = navMode != DISABLED_TAP_ZONES,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = webtoonSidePaddingPref,
                    valueRange = MangaReaderSettings.WEBTOON_PADDING_MIN..MangaReaderSettings.WEBTOON_PADDING_MAX,
                    title = stringResource(MR.strings.pref_webtoon_side_padding),
                    valueText = { numberFormat.format(it / 100f) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.hideThreshold),
                    entries = mapOf(
                        MangaReaderSettings.ReaderHideThreshold.HIGHEST to
                            stringResource(MR.strings.pref_highest),
                        MangaReaderSettings.ReaderHideThreshold.HIGH to stringResource(MR.strings.pref_high),
                        MangaReaderSettings.ReaderHideThreshold.LOW to stringResource(MR.strings.pref_low),
                        MangaReaderSettings.ReaderHideThreshold.LOWEST to stringResource(
                            MR.strings.pref_lowest,
                        ),
                    ),
                    title = stringResource(MR.strings.pref_hide_threshold),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.cropBorders),
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.dualPageInvert),
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(
                        settingBinder,
                        settings.webtoon.dualPageRotateToFitInvert,
                    ),
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.doubleTapZoom),
                    title = stringResource(platformPresentation.pointer.doubleTapZoomLabel),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.webtoon.disableZoomOut),
                    title = stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                ),
            ),
        )
    }

    @Composable
    private fun getNavigationGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
        deviceControls: ViewerDeviceControls,
    ): Preference.PreferenceGroup {
        val readWithVolumeKeysPref = settings.profilePreference(settingBinder, settings.navigation.volumeKeys)
        val readWithVolumeKeys by readWithVolumeKeysPref.collectAsState()

        val verticalNavigator by settings.profilePreference(settingBinder, settings.navigation.verticalNavigator)
            .collectAsState()
        val verticalNavigatorHeightPref =
            settings.profilePreference(settingBinder, settings.navigation.verticalNavigatorHeight)

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.navigation),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readWithVolumeKeysPref,
                    title = stringResource(MR.strings.pref_read_with_volume_keys),
                    visible = deviceControls.volumeKeys,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.navigation.volumeKeysInverted),
                    title = stringResource(MR.strings.pref_read_with_volume_keys_inverted),
                    visible = deviceControls.volumeKeys && readWithVolumeKeys,
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = settings.profilePreference(settingBinder, settings.navigation.verticalNavigator),
                    entries = ReadingMode.choices
                        .associate { it to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_vertical_navigator),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(
                        settingBinder,
                        settings.navigation.verticalNavigatorOnLeft,
                    ),
                    title = stringResource(MR.strings.pref_webtoon_vertical_navigator_on_left),
                    visible = verticalNavigator.isNotEmpty(),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = verticalNavigatorHeightPref,
                    valueRange = 65..100,
                    steps = 6,
                    title = stringResource(MR.strings.pref_vertical_navigator_height),
                    visible = verticalNavigator.isNotEmpty(),
                ),
            ),
        )
    }

    @Composable
    private fun getAutoScrollGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
        deviceControls: ViewerDeviceControls,
    ): Preference.PreferenceGroup {
        val autoScrollEnabledPref = settings.profilePreference(settingBinder, settings.navigation.autoScrollEnabled)
        val autoScrollEnabled by autoScrollEnabledPref.collectAsState()
        val autoScrollSpeedPref = settings.profilePreference(settingBinder, settings.navigation.autoScrollSpeed)

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_auto_scroll),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = autoScrollEnabledPref,
                    title = stringResource(MR.strings.pref_enable_auto_scroll),
                    subtitle = stringResource(
                        if (deviceControls.volumeKeys) {
                            MR.strings.pref_auto_scroll_summary_volume_keys
                        } else {
                            MR.strings.pref_auto_scroll_summary
                        },
                    ),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = autoScrollSpeedPref,
                    valueRange = MangaReaderSettings.AUTO_SCROLL_SPEED_RANGE,
                    title = stringResource(MR.strings.pref_auto_scroll_speed),
                    valueText = { stringResource(MangaReaderSettings.AutoScrollLevelLabels[it]) },
                    visible = autoScrollEnabled,
                ),
            ),
        )
    }

    @Composable
    private fun getPageTextGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_page_text_translation),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.pageText.translationOverlay),
                    title = stringResource(MR.strings.pref_page_text_translation_overlay),
                    subtitle = stringResource(platformPresentation.pointer.translateEveryTextSummary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(
                        settingBinder,
                        settings.pageText.processAheadOnlyOnUnmeteredNetwork,
                    ),
                    title = stringResource(MR.strings.pref_page_text_process_ahead_unmetered),
                    subtitle = stringResource(MR.strings.pref_page_text_process_ahead_unmetered_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(
                        settingBinder,
                        settings.pageText.processAheadOnlyWhileCharging,
                    ),
                    title = stringResource(MR.strings.pref_page_text_process_ahead_charging),
                    subtitle = stringResource(MR.strings.pref_page_text_process_ahead_charging_summary),
                ),
            ),
        )
    }

    @Composable
    private fun getActionsGroup(
        settings: MangaReaderSettings,
        settingBinder: ViewerSettingBinder,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_reader_actions),
            preferenceItems = listOfNotNull(
                platformPresentation.pointer.pageActionsOnLongPressLabel?.let { label ->
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.profilePreference(settingBinder, settings.reading.readWithLongTap),
                        title = stringResource(label),
                    )
                },
                Preference.PreferenceItem.SwitchPreference(
                    preference = settings.profilePreference(settingBinder, settings.reading.folderPerManga),
                    title = stringResource(MR.strings.pref_create_folder_per_manga),
                ),
            ),
        )
    }
}

@Composable
private fun <T> MangaReaderSettings.profilePreference(
    binder: ViewerSettingBinder,
    definition: ViewerSettingDefinition<T>,
): CorePreference<T> {
    return remember(binder, definition) { binder.bind(definition).asProfilePreference() }
}
