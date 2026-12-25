package app.katari.sync.client.setting.scope

/**
 * `MangaReaderPreferences`, `EntryEnhancePreferences`, `UserUpscalerDescriptions` and `SdWebUiUpscalerList`. How pages read syncs. What
 * depends on the screen or the device's keys stays unless the person syncs it; its network and power, its storage,
 * e-ink refreshes and one-off hints stay.
 */
internal val MangaReaderScopes = PreferenceScopeTable(SettingsArea.READERS) {
    person(
        "pref_page_turn",
        "pref_double_tap_anim_speed",
        "pref_show_page_number_key",
        "pref_vertical_navigator",
        "pref_vertical_navigator_on_left",
        "pref_show_reading_mode",
        "pref_default_reading_mode_key",
        "pref_enable_double_tap_zoom_webtoon",
        "pref_image_scale_type_key",
        "pref_zoom_start_key",
        "pref_reader_theme_key",
        "chapter_transition",
        "crop_borders",
        "crop_borders_webtoon",
        "image_scaling",
        "image_sharpening",
        "image_enhancement_preset",
        "navigate_pan",
        "landscape_zoom",
        "skip_read",
        "skip_filtered",
        "skip_dupe",
        "webtoon_disable_zoom_out",
        "reader_auto_scroll",
        "reader_tool_layout",
        "reader_auto_scroll_speed",
        "reader_chapter_music",
        "reader_music_volume",
        "reader_page_text_translation_overlay",
        "pref_grayscale",
        "pref_inverted_colors",
        "reader_long_tap",
        "reader_navigation_mode_pager",
        "reader_navigation_mode_webtoon",
        "reader_tapping_inverted",
        "reader_tapping_inverted_webtoon",
        "reader_navigation_overlay_on_start",
    )
    // The name, file and scale of each upscaling model the person added, which series on other devices may pick
    personPrefix("image_enhancement_user_model_")

    // The screen and the device's keys: orientation, system bars, cutout, two-page spreads, padding and sizes in
    // pixels, volume keys
    deviceByDefault(
        "pref_default_orientation_type_key",
        "pref_reader_show_status_bar",
        "pref_reader_show_navigation_bar",
        "cutout_short",
        "pref_keep_screen_on_key",
        "pref_vertical_navigator_height",
        "webtoon_side_padding",
        "reader_hide_threshold",
        "pref_pager_page_layout",
        "pref_dual_page_split",
        "pref_dual_page_invert",
        "pref_dual_page_split_webtoon",
        "pref_dual_page_invert_webtoon",
        "pref_dual_page_rotate",
        "pref_dual_page_rotate_invert",
        "pref_dual_page_rotate_webtoon",
        "pref_dual_page_rotate_invert_webtoon",
        "pref_custom_brightness_key",
        "custom_brightness_value",
        "pref_color_filter_key",
        "color_filter_value",
        "color_filter_mode",
        "reader_volume_keys",
        "reader_volume_keys_inverted",
    )
    device(
        DeviceBound.NETWORK,
        "pref_reader_load_ahead_only_over_wifi",
        "reader_page_text_process_ahead_unmetered_only",
        "reader_page_text_process_ahead_charging_only",
    )
    device(DeviceBound.STORAGE, "create_folder_per_manga")
    // The upscalers a Stable Diffusion WebUI server set up on this device listed, in its connection's own file
    device(DeviceBound.INSTALLED, "sd-webui-upscalers")
    device(DeviceBound.APP, "reader_input_guide_shown", "reader_navigation_overlay_new_user")

    // Keys of earlier versions, read only by the migrations that converted them
    device(
        DeviceBound.APP,
        "pref_webtoon_vertical_navigator",
        "pref_webtoon_vertical_navigator_on_left",
        "always_show_chapter_transition",
        "pref_enable_transitions_key",
        "pref_reader_flash",
    )

    // ReaderBasePreferences: the display's colour profile
    device(DeviceBound.HARDWARE, "pref_display_profile_key")

    // ReaderEInkPreferences: whether the screen is e-ink, and how the readers refresh it
    device(
        DeviceBound.HARDWARE,
        "reader_eink_screen",
        "pref_reader_flash_duration",
        "pref_reader_flash_interval",
        "pref_reader_flash_mode",
    )

    // ReaderChapterPreparationPreferences: preparing the next chapter ahead fetches it over the network, per settings
    // surface; the old key it was converted from and which surfaces were converted.
    device(DeviceBound.NETWORK, "reader_prepare_next_chapter")
    devicePrefix(DeviceBound.NETWORK, "reader_prepare_next_chapter:")
    device(DeviceBound.APP, "reader_prepare_next_chapter_migrated_surfaces")

    // EntryEnhancePreferences, in the store all profiles share: what to enhance syncs, as Translate's does
    person("enhance_new_chapters", "enhance_ahead_while_reading")
    device(DeviceBound.NETWORK, "enhance_only_while_charging", "enhance_only_over_wifi")
    device(DeviceBound.APP, "enhance_queue_paused")
}
