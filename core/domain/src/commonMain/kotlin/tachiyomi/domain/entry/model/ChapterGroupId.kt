package tachiyomi.domain.entry.model

/**
 * One section of [entryId]'s chapter list: its [EntryChapterGroup] with [groupKey], or a run of its chapters in no group
 * when null. Such a run is told from the others by [afterGroupKey], the group read right before it, which is null for
 * the run read first.
 */
data class ChapterGroupId(
    val entryId: Long,
    val groupKey: String?,
    val afterGroupKey: String? = null,
) {
    /** The section's key within its entry, as the database and backups store it; [fromStoredKey] reads it back. */
    val storedKey: String
        get() = groupKey ?: afterGroupKey?.let { AFTER_GROUP_MARK + it }.orEmpty()

    companion object {
        // A control character, which no source's group key starts with
        private const val AFTER_GROUP_MARK = "\u001F"

        fun fromStoredKey(entryId: Long, key: String): ChapterGroupId = when {
            key.isEmpty() -> ChapterGroupId(entryId, groupKey = null)
            key.startsWith(AFTER_GROUP_MARK) ->
                ChapterGroupId(entryId, groupKey = null, afterGroupKey = key.removePrefix(AFTER_GROUP_MARK))
            else -> ChapterGroupId(entryId, key)
        }
    }
}
