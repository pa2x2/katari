package eu.kanade.tachiyomi.data.backup.conversion.lnreader.settings

import eu.kanade.tachiyomi.data.backup.conversion.lnreader.settings.LnReaderStoredSettings.Companion.AVAILABLE_PLUGINS

/**
 * LNReader's settings kept under keys of their own that Katari has nothing for, which the report lists by their keys,
 * and the keys the report leaves out: from LNReader/lnreader v2.1.4 a0c20e209c8b (workspace research/09).
 */
internal object LnReaderSettingKeys {
    val NO_COUNTERPART = setOf(
        "CUSTOM_ACCENT_COLOR",
        "APP_LOCALE",
        "SHOW_LAST_UPDATE_TIME",
        "GENRE_TAXONOMY",
        "snippetEditorHighlightMode",
    )

    /**
     * Kept by the app rather than chosen by a person: caches, one-time flags, timestamps and the skipped app update;
     * numbers, which LNReader's backup never holds; tracker sign-ins (D087); and keys LNReader leaves out of backups,
     * which older versions may still hold.
     */
    val IGNORED = setOf(
        AVAILABLE_PLUGINS,
        "LAST_USED_PLUGIN",
        "IS_ONBOARDED",
        "TRACKER_MIGRATION_V1_COMPLETED",
        "IGNORED_UPDATE_VERSION",
        "LAST_UPDATE_CHECK",
        "APP_THEME_ID",
        "TRACKERS",
        "ACTIVE_TRACKER",
        "TRACKED_NOVEL_PREFIX",
        "INSTALL_PLUGINS",
        "APP_SERVICE",
        "SELF_HOST_BACKUP",
        "LAST_UPDATE_TIME",
    )

    /**
     * Keys of one novel each: the last chapter read, which Katari works out from the chapters (D086), the reader's page,
     * a number, and a migration flag.
     */
    val IGNORED_PREFIXES = listOf("LAST_READ_PREFIX_", "NOVEL_PAGE_INDEX_PREFIX_", "TRACKED_NOVEL_MIGRATION_V1_")
}
