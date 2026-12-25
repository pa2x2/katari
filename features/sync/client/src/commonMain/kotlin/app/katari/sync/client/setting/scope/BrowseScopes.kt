package app.katari.sync.client.setting.scope

/** Sources, extensions, feeds and migration: `SourcePreferences` and `GlobalSourcePreferences`. */
internal val BrowseScopes = PreferenceScopeTable(SettingsArea.BROWSE) {
    // SourcePreferences
    person(
        "apply_content_warnings_to_installed",
        "pref_display_mode_catalogue",
        "incognito_extensions",
        "browse_hide_in_library_items",
        "highest_content_rating",
    )
    menu(MenuSettings.CONTENT_WARNINGS) {
        person("enabled_content_warnings", "hide_not_rated_extensions")
    }
    menu(MenuSettings.MIGRATION_OPTIONS) {
        person(
            "pref_migration_sorting",
            "pref_migration_direction",
            "migration_sources",
            "migration_remove_downloads",
            "migration_deep_search",
            "migration_prioritize_by_chapters",
            "migration_hide_unmatched",
            "migration_hide_without_updates",
        )
    }
    personPrefix("pref_source_display_mode_")
    // Cover sizes fit the screen
    deviceByDefault("pref_browse_cover_size")
    deviceByDefaultPrefix("pref_source_cover_size_")
    menu(MenuSettings.SOURCES) {
        person("source_languages", "hidden_sources", "pinned_sources")
    }
    menu(MenuSettings.SAVED_FEEDS) {
        person("saved_feed_presets", "saved_source_feeds")
    }

    // Keys of earlier versions, read only to convert them: hidden and pinned sources before one set held them, the
    // 18+ switch before content warnings, the repositories before they had their own table, and the migration options
    // before only the download choice was remembered, and each source's display mode before Browse had a layout.
    device(
        DeviceBound.APP,
        "hidden_catalogues",
        "hidden_manga_catalogues",
        "hidden_anime_catalogues",
        "pinned_catalogues",
        "pinned_anime_catalogues",
        "show_nsfw_source",
        "extension_repos",
        "migration_flags",
    )
    devicePrefix(DeviceBound.APP, "pref_display_mode_catalogue_")

    // GlobalSourcePreferences: how many installed extensions have updates
    device(DeviceBound.APP, "ext_updates_count")
}
