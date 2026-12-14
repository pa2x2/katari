package tachiyomi.domain.entry.migration

import tachiyomi.domain.library.model.EntryRuleMode

/**
 * What a migration carries of an entry's choices about its new chapters, by action: each one the source made, where
 * the target still follows the library's rule. A carried choice only ever sets, so the target keeps its own.
 */
data class MigrationNewChapterModes(val modes: Map<String, EntryRuleMode>) {
    fun appliedTo(target: MigrationNewChapterModes) = MigrationNewChapterModes(
        target.modes + modes.filterKeys { action -> target.modes[action] == null }
            .filterValues { it != EntryRuleMode.FOLLOW_RULES },
    )
}
