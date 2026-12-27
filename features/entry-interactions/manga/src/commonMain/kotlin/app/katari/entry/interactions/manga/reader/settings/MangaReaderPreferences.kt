package app.katari.entry.interactions.manga.reader.settings

import app.katari.core.image.draw.ImageScaling
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.chrome.ui.tap.DISABLED_TAP_ZONES
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.coerceIn
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.preference.getEnumSet

/**
 * Profile preference storage for the manga reader surface.
 *
 * Preferences keep their historical keys so existing profiles and migrations remain compatible; settings
 * definitions wrap these preferences in [MangaReaderSettingsProvider].
 */
internal class MangaReaderPreferences(
    preferenceStore: PreferenceStore,
) {
    // region General

    /** Whether the desktop reader's guide to the mouse and keys has been shown and dismissed. */
    val inputGuideShown: Preference<Boolean> = preferenceStore.getBoolean("reader_input_guide_shown", false)

    val pageTurn: Preference<PageTurn> = preferenceStore.getEnum(
        MangaReaderSettings.PAGE_TURN_PREFERENCE_KEY,
        PageTurn.SLIDE,
    )

    val loadAheadOnlyOverWifi: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_reader_load_ahead_only_over_wifi",
        true,
    )

    val doubleTapAnimSpeed: Preference<Int> = preferenceStore.getInt("pref_double_tap_anim_speed", 500)

    val showPageNumber: Preference<Boolean> = preferenceStore.getBoolean("pref_show_page_number_key", true)

    val verticalNavigator: Preference<Set<ReadingMode>> = preferenceStore.getEnumSet(
        MangaReaderSettings.VERTICAL_NAVIGATOR_PREFERENCE_KEY,
        emptySet(),
    )

    val verticalNavigatorOnLeft: Preference<Boolean> = preferenceStore.getBoolean(
        MangaReaderSettings.VERTICAL_NAVIGATOR_ON_LEFT_PREFERENCE_KEY,
        false,
    )

    val verticalNavigatorHeight: Preference<Int> = preferenceStore.getInt(
        "pref_vertical_navigator_height",
        65,
    )

    val showReadingMode: Preference<Boolean> = preferenceStore.getBoolean("pref_show_reading_mode", true)

    val showStatusBar: Preference<Boolean> = preferenceStore.getBoolean(
        MangaReaderSettings.SHOW_STATUS_BAR_PREFERENCE_KEY,
        false,
    )

    val showNavigationBar: Preference<Boolean> = preferenceStore.getBoolean(
        MangaReaderSettings.SHOW_NAVIGATION_BAR_PREFERENCE_KEY,
        false,
    )

    val drawUnderCutout: Preference<Boolean> = preferenceStore.getBoolean("cutout_short", true)

    val keepScreenOn: Preference<Boolean> = preferenceStore.getBoolean("pref_keep_screen_on_key", false)

    val pictureEnhancement = PictureEnhancementSettings(
        MangaReaderSettings.PROVIDER_ID,
        presetPreference = preferenceStore.getString("image_enhancement_preset", ""),
        scalingPreference = preferenceStore.getEnum("image_scaling", ImageScaling.STANDARD),
        sharpeningPreference = preferenceStore.getInt("image_sharpening", 0),
    )

    val defaultReadingMode: Preference<Int> = preferenceStore.getInt(
        "pref_default_reading_mode_key",
        ReadingMode.RIGHT_TO_LEFT.flagValue,
    )

    val defaultOrientationType: Preference<Int> = preferenceStore.getInt(
        "pref_default_orientation_type_key",
        ReaderOrientation.FREE.flagValue,
    )

    val webtoonDoubleTapZoomEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_enable_double_tap_zoom_webtoon",
        true,
    )

    val imageScaleType: Preference<Int> = preferenceStore.getInt("pref_image_scale_type_key", 1)

    val zoomStart: Preference<Int> = preferenceStore.getInt("pref_zoom_start_key", 1)

    val readerTheme: Preference<Int> = preferenceStore.getInt("pref_reader_theme_key", 1)

    val chapterTransitionMode: Preference<ChapterTransitionMode> = preferenceStore.getEnum(
        MangaReaderSettings.CHAPTER_TRANSITION_PREFERENCE_KEY,
        ChapterTransitionMode.ALWAYS,
    )

    val cropBorders: Preference<Boolean> = preferenceStore.getBoolean("crop_borders", false)

    val navigateToPan: Preference<Boolean> = preferenceStore.getBoolean("navigate_pan", true)

    val landscapeZoom: Preference<Boolean> = preferenceStore.getBoolean("landscape_zoom", true)

    val cropBordersWebtoon: Preference<Boolean> = preferenceStore.getBoolean("crop_borders_webtoon", false)

    val webtoonSidePadding: Preference<Int> = preferenceStore.getInt(
        "webtoon_side_padding",
        MangaReaderSettings.WEBTOON_PADDING_MIN,
    )

    val readerHideThreshold: Preference<MangaReaderSettings.ReaderHideThreshold> = preferenceStore.getEnum(
        "reader_hide_threshold",
        MangaReaderSettings.ReaderHideThreshold.LOW,
    )

    val folderPerManga: Preference<Boolean> = preferenceStore.getBoolean("create_folder_per_manga", false)

    val skipRead: Preference<Boolean> = preferenceStore.getBoolean("skip_read", false)

    val skipFiltered: Preference<Boolean> = preferenceStore.getBoolean("skip_filtered", true)

    val skipDupe: Preference<Boolean> = preferenceStore.getBoolean("skip_dupe", false)

    val chapterMusic: Preference<Boolean> = preferenceStore.getBoolean("reader_chapter_music", true)

    val musicVolume: Preference<Int> = preferenceStore.getInt("reader_music_volume", 70)

    val webtoonDisableZoomOut: Preference<Boolean> = preferenceStore.getBoolean("webtoon_disable_zoom_out", false)

    val autoScrollEnabled: Preference<Boolean> = preferenceStore.getBoolean("reader_auto_scroll", false)

    val toolLayout: Preference<ViewerToolLayout<MangaReaderTool>> = preferenceStore.getObjectFromString(
        "reader_tool_layout",
        MangaReaderTool.catalogue.default,
        serializer = MangaReaderTool.catalogue::encode,
        deserializer = MangaReaderTool.catalogue::decode,
    )

    val pageTextTranslationOverlay: Preference<Boolean> =
        preferenceStore.getBoolean("reader_page_text_translation_overlay", true)

    val pageTextProcessAheadOnlyOnUnmeteredNetwork: Preference<Boolean> =
        preferenceStore.getBoolean("reader_page_text_process_ahead_unmetered_only", true)

    val pageTextProcessAheadOnlyWhileCharging: Preference<Boolean> =
        preferenceStore.getBoolean("reader_page_text_process_ahead_charging_only", false)

    val autoScrollSpeed: Preference<Int> = preferenceStore.getInt(
        "reader_auto_scroll_speed",
        MangaReaderSettings.AUTO_SCROLL_LEVEL_DEFAULT,
    ).coerceIn(MangaReaderSettings.AUTO_SCROLL_SPEED_RANGE)

    // endregion

    val pagerPageLayout: Preference<ReaderPageLayout> = preferenceStore.getEnum(
        "pref_pager_page_layout",
        ReaderPageLayout.AUTOMATIC,
    )

    // region Split two-page spread

    val dualPageSplitPaged: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_split", false)

    val dualPageInvertPaged: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_invert", false)

    val dualPageSplitWebtoon: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_split_webtoon", false)

    val dualPageInvertWebtoon: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_invert_webtoon", false)

    val dualPageRotateToFit: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_rotate", false)

    val dualPageRotateToFitInvert: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_invert",
        false,
    )

    val dualPageRotateToFitWebtoon: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_webtoon",
        false,
    )

    val dualPageRotateToFitInvertWebtoon: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_invert_webtoon",
        false,
    )

    // endregion

    // region Color filter

    val customBrightness: Preference<Boolean> = preferenceStore.getBoolean("pref_custom_brightness_key", false)

    val customBrightnessValue: Preference<Int> = preferenceStore.getInt("custom_brightness_value", 0)

    val colorFilter: Preference<Boolean> = preferenceStore.getBoolean("pref_color_filter_key", false)

    val colorFilterValue: Preference<Int> = preferenceStore.getInt("color_filter_value", 0)

    val colorFilterMode: Preference<Int> = preferenceStore.getInt("color_filter_mode", 0)

    val grayscale: Preference<Boolean> = preferenceStore.getBoolean("pref_grayscale", false)

    val invertedColors: Preference<Boolean> = preferenceStore.getBoolean("pref_inverted_colors", false)

    // endregion

    // region Controls

    val readWithLongTap: Preference<Boolean> = preferenceStore.getBoolean("reader_long_tap", true)

    val readWithVolumeKeys: Preference<Boolean> = preferenceStore.getBoolean("reader_volume_keys", false)

    val readWithVolumeKeysInverted: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_volume_keys_inverted",
        false,
    )

    val navigationModePager: Preference<Int> = preferenceStore.getInt(
        "reader_navigation_mode_pager",
        DISABLED_TAP_ZONES,
    )

    val navigationModeWebtoon: Preference<Int> = preferenceStore.getInt(
        "reader_navigation_mode_webtoon",
        DISABLED_TAP_ZONES,
    )

    val pagerNavInverted: Preference<MangaReaderSettings.TappingInvertMode> = preferenceStore.getEnum(
        "reader_tapping_inverted",
        MangaReaderSettings.TappingInvertMode.NONE,
    )

    val webtoonNavInverted: Preference<MangaReaderSettings.TappingInvertMode> = preferenceStore.getEnum(
        "reader_tapping_inverted_webtoon",
        MangaReaderSettings.TappingInvertMode.NONE,
    )

    val showNavigationOverlayNewUser: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_navigation_overlay_new_user",
        true,
    )

    val showNavigationOverlayOnStart: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_navigation_overlay_on_start",
        false,
    )

    // endregion
}
