package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.source.entry.EntryType

/**
 * What one library update checks, as its work chain keeps it until the update runs.
 *
 * @property automatic queued by the profile's schedule rather than by the user.
 * @property categoryId with [sourceId] and [entryType], limits an update that follows the rules to one page.
 * @property selectionName the [LibraryUpdateSelectionFile] listing the entries to check whatever the rules say.
 * @property skippedOfLatest checks the entries the latest update skipped by rules.
 */
data class LibraryUpdateInput(
    val profileId: Long,
    val automatic: Boolean = false,
    val categoryId: Long? = null,
    val sourceId: Long? = null,
    val entryType: EntryType? = null,
    val selectionName: String? = null,
    val skippedOfLatest: Boolean = false,
) {
    /** This input as text; updates queued with it stay queued across app updates, so the keys never change. */
    fun encode(): Map<String, String> = buildMap {
        put(KEY_PROFILE, profileId.toString())
        if (automatic) put(KEY_AUTOMATIC, true.toString())
        categoryId?.let { put(KEY_CATEGORY, it.toString()) }
        sourceId?.let { put(KEY_SOURCE, it.toString()) }
        entryType?.let { put(KEY_ENTRY_TYPE, it.name) }
        selectionName?.let { put(KEY_SELECTION, it) }
        if (skippedOfLatest) put(KEY_SKIPPED_OF_LATEST, true.toString())
    }

    companion object {
        /** The profile an [encode]d input runs for, or null when it names none. */
        fun profileIdOf(encoded: Map<String, String>): Long? = encoded[KEY_PROFILE]?.toLongOrNull()

        /** The input [encode] gave [encoded], or null when it names no profile. */
        fun decode(encoded: Map<String, String>): LibraryUpdateInput? = LibraryUpdateInput(
            profileId = profileIdOf(encoded) ?: return null,
            automatic = encoded[KEY_AUTOMATIC].toBoolean(),
            categoryId = encoded[KEY_CATEGORY]?.toLongOrNull(),
            sourceId = encoded[KEY_SOURCE]?.toLongOrNull(),
            entryType = encoded[KEY_ENTRY_TYPE]?.let { name -> EntryType.entries.find { it.name == name } },
            selectionName = encoded[KEY_SELECTION],
            skippedOfLatest = encoded[KEY_SKIPPED_OF_LATEST].toBoolean(),
        )

        private const val KEY_PROFILE = "profile"
        private const val KEY_AUTOMATIC = "automatic"
        private const val KEY_CATEGORY = "category"
        private const val KEY_SOURCE = "source"
        private const val KEY_ENTRY_TYPE = "entry_type"
        private const val KEY_SELECTION = "selection"
        private const val KEY_SKIPPED_OF_LATEST = "skipped_of_latest"
    }
}
