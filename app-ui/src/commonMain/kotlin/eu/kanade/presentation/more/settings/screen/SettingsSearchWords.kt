package eu.kanade.presentation.more.settings.screen

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * Everyday words that settings search also finds a page or setting by, keyed by its title. They are never shown, so
 * translators can pick what people say in their language.
 */
internal val SETTINGS_SEARCH_WORDS: Map<StringResource, StringResource> = mapOf(
    MR.strings.label_data_storage to MR.strings.settings_search_words_storage,
    MR.strings.pref_storage_location to MR.strings.settings_search_words_storage_location,
    MR.strings.pref_caches to MR.strings.settings_search_words_storage,
    MR.strings.pref_automatic_backups to MR.strings.settings_search_words_automatic_backups,
    MR.strings.pref_create_backup to MR.strings.settings_search_words_create_backup,
    MR.strings.backup_conversion_title to MR.strings.settings_search_words_bring_over,
    MR.strings.pref_theme_mode to MR.strings.settings_search_words_light_or_dark,
    MR.strings.pref_dark_theme_pure_black to MR.strings.settings_search_words_pure_black,
    MR.strings.pref_interface_size to MR.strings.settings_search_words_interface_size,
    MR.strings.pref_home_screen_tabs to MR.strings.settings_search_words_home_tabs,
    MR.strings.pref_library_update_interval to MR.strings.settings_search_words_automatic_updates,
    MR.strings.pref_library_update_restriction to MR.strings.settings_search_words_update_restrictions,
    MR.strings.downloads to MR.strings.settings_search_words_downloads,
    MR.strings.pref_remove_after_read to MR.strings.settings_search_words_remove_after_read,
    MR.strings.lock_with_biometrics to MR.strings.settings_search_words_require_unlock,
    MR.strings.secure_screen to MR.strings.settings_search_words_secure_screen,
    MR.strings.pref_highest_content_rating to MR.strings.settings_search_words_content_rating,
    MR.strings.pref_category_notifications to MR.strings.settings_search_words_notifications,
    MR.strings.profiles_title to MR.strings.settings_search_words_profiles,
    MR.strings.sync_title to MR.strings.settings_search_words_sync,
    MR.strings.tts_title to MR.strings.settings_search_words_tts,
    MR.strings.text_recognition_title to MR.strings.settings_search_words_text_recognition,
    MR.strings.image_enhancement_title to MR.strings.settings_search_words_image_enhancement,
    MR.strings.video_enhancement_title to MR.strings.settings_search_words_video_enhancement,
    MR.strings.pref_dns_over_https to MR.strings.settings_search_words_dns,
    MR.strings.pref_clear_cookies to MR.strings.settings_search_words_clear_cookies,
    MR.strings.pref_refresh_library_covers to MR.strings.settings_search_words_refresh_covers,
    MR.strings.pref_keep_screen_on to MR.strings.settings_search_words_keep_screen_on,
    MR.strings.pref_book_document_reader_keep_screen_alive to MR.strings.settings_search_words_keep_screen_on,
    MR.strings.pref_read_with_volume_keys to MR.strings.settings_search_words_volume_keys,
    MR.strings.pref_incognito_mode to MR.strings.settings_search_words_incognito,
    MR.strings.label_downloaded_only to MR.strings.settings_search_words_downloaded_only,
)
