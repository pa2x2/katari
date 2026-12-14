package tachiyomi.data.library

import tachiyomi.domain.library.model.EntryRuleMode

/** A mode column's value; [EntryRuleMode.FOLLOW_RULES] has none, as an entry that follows the rules has no row. */
internal fun String?.toEntryRuleMode(): EntryRuleMode = this?.let { EntryRuleMode.valueOf(it.uppercase()) }
    ?: EntryRuleMode.FOLLOW_RULES

internal fun EntryRuleMode.toColumn(): String = name.lowercase()
