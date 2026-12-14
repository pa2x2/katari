package eu.kanade.tachiyomi.data.backup.conversion.mihon

/**
 * Settings only a fork of Mihon or Aniyomi has, which Katari has nothing for (D118). Their keys reach the Mihon settings
 * either way, as Aniyomi passes on the keys it doesn't know.
 */
internal object ForkSettings {
    val NO_COUNTERPART = setOf(
        // TachiyomiSY's reader actions (ReaderPreferences.kt; jobobby04/TachiyomiSY 5c77cad3039d)
        "eh_util_autoscroll_interval",
        "eh_util_autoscroll_gestures",
        "eh_util_autoscroll_gesture_toasts",
        // Anikku's Discord settings (ConnectionsPreferences.kt; komikku-app/anikku 6e35b41f)
        "pref_enable_discord_rpc",
        "pref_discord_rpc_status",
        "pref_discord_rpc_incognito",
        "discord_rpc_incognito_categories",
        "pref_discord_rpc_use_chapter_titles",
        "pref_discord_custom_message",
        "pref_discord_show_progress",
        "pref_discord_show_timestamp",
        "pref_discord_show_buttons",
        "pref_discord_show_download_button",
        "pref_discord_show_discord_button",
    )
}
