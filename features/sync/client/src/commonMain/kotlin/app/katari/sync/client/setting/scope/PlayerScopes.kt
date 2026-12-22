package app.katari.sync.client.setting.scope

/**
 * The video player: `AnimePlayerPreferences`, `AnimePlayerDevicePreferences` and `SubtitleSearchPreferences`. Playback
 * habits, how videos are enhanced and the online subtitle search sync; picture-in-picture, background playback,
 * orientation, quality and brightness suit the device and its screen, so they stay unless the person syncs them.
 * Hardware decoding is turned off for this device's own decoder, and audio timing is set for its own sound outputs, so
 * they never sync.
 */
internal val PlayerScopes = PreferenceScopeTable(SettingsArea.PLAYERS) {
    person(
        "enable_anime_seek_preview",
        "anime_seek_step_seconds",
        "anime_auto_play_next",
        "anime_marker_skip",
        "anime_find_intro_times_online",
        "anime_intro_times_from_aniskip",
        "anime_intro_times_from_theintrodb",
        "anime_intro_times_from_introdb",
        "anime_default_playback_speed_percent",
        "anime_shows_remaining_time",
        "anime_player_tool_layout",
        "anime_subtitles_in_picture",
        "video_enhancement_preset",
        "video_scaling",
        "video_sharpening",
        "subtitle_search_find_online",
        "subtitle_search_turned_off_services",
        "subtitle_search_languages",
        "subtitle_search_machine_translated",
    )
    menu(MenuSettings.DEFAULT_SUBTITLE_LOOK) {
        person(
            "anime_default_subtitle_position",
            "anime_default_subtitle_text_size",
            "anime_default_subtitle_text_color",
            "anime_default_subtitle_background_color",
            "anime_default_subtitle_background_opacity",
            "anime_default_subtitle_text_edge",
        )
    }
    deviceByDefault(
        "enable_anime_picture_in_picture",
        "anime_background_playback",
        "anime_preferred_quality_height",
        "anime_player_orientation",
        "anime_player_remember_brightness",
    )
    device(DeviceBound.HARDWARE, "anime_player_hardware_decoding")
    devicePrefix(DeviceBound.HARDWARE, "anime_audio_timing_")
    device(DeviceBound.APP, "anime_gesture_guide_shown_seek_swipe")
}
