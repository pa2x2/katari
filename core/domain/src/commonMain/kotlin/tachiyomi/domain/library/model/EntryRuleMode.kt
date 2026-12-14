package tachiyomi.domain.library.model

/** How one entry treats a rule the library sets for every entry, such as which entries an update checks. */
enum class EntryRuleMode {
    FOLLOW_RULES,

    /** Done for the entry whatever the library's rule says. */
    ALWAYS,

    /** Never done for the entry automatically. */
    NEVER,
}
