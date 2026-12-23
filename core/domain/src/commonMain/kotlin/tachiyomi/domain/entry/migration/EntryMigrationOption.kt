package tachiyomi.domain.entry.migration

/** What a migration carries over, captured before it runs: the person's choices, and [SAME_SERIES]. */
enum class EntryMigrationOption {
    CHILD_STATE,
    CATEGORIES,
    NOTES,

    /** The name the person gave the entry; one they gave the target stays. */
    DISPLAY_NAME,
    CUSTOM_COVER,
    REMOVE_SOURCE_DOWNLOADS,

    /**
     * Not the person's to choose: the extension says the target is what the entry became, rather than the same series
     * at another source. The target then loses nothing it already has: a chapter read or bookmarked in either stays so,
     * and a target already in the library keeps its own look and gains the entry's categories and notes.
     */
    SAME_SERIES,
}

/**
 * A migration's mode and chosen options as `entry_migration_operations.intent_fingerprint` holds them:
 * `MODE:OPTION,OPTION`, options by name and sorted. A replayed migration must match it exactly, and sync reads the
 * options back from it so other devices carry over what this one did.
 */
object EntryMigrationFingerprint {
    fun of(mode: String, options: Set<EntryMigrationOption>): String =
        mode + ":" + options.map(EntryMigrationOption::name).sorted().joinToString(",")

    /** The options of [fingerprint]; a name this version doesn't know is left out. */
    fun options(fingerprint: String): Set<EntryMigrationOption> = fingerprint.substringAfter(':', "")
        .split(',')
        .mapNotNullTo(HashSet()) { name -> EntryMigrationOption.entries.firstOrNull { it.name == name } }
}
