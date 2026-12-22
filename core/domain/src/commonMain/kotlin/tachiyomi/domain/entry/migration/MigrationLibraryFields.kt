package tachiyomi.domain.entry.migration

/** The fields of an entry's library state that a migration sets on its target. */
data class MigrationLibraryFields(
    val favorite: Boolean,
    val libraryPinned: Boolean,
    val chapterFlags: Long,
    val dateAdded: Long,
    val notes: String,
) {
    /** How a migration that replaces this entry leaves it: out of the library, unpinned, as if never added. */
    fun replaced(): MigrationLibraryFields = copy(favorite = false, libraryPinned = false, dateAdded = 0L)
}

/**
 * What [target] holds after [source] migrated to it: in the library, pinned if either was, with the source's chapter
 * display and filters, the source's date added when it replaces the source ([replace]) or [now] when it is a copy, and
 * the source's notes when [carryNotes]. When the source instead [joins] a target already in the library, the target
 * keeps its chapter display and filters, the earlier date added counts, and the notes of both are kept.
 */
fun migratedLibraryFields(
    source: MigrationLibraryFields,
    target: MigrationLibraryFields,
    replace: Boolean,
    carryNotes: Boolean,
    joins: Boolean,
    now: Long,
): MigrationLibraryFields = MigrationLibraryFields(
    favorite = true,
    libraryPinned = source.libraryPinned || target.libraryPinned,
    chapterFlags = if (joins) target.chapterFlags else source.chapterFlags,
    dateAdded = when {
        joins -> listOf(source.dateAdded, target.dateAdded).filter { it > 0L }.minOrNull() ?: 0L
        replace -> source.dateAdded
        else -> now
    },
    notes = when {
        !carryNotes -> target.notes
        joins -> joinedNotes(target.notes, source.notes)
        else -> source.notes
    },
)

/** Notes already joined once are left alone, as carrying a later edit of the old series joins them again. */
private fun joinedNotes(target: String, source: String): String = when {
    source.isBlank() || source in target -> target
    target.isBlank() -> source
    else -> "$target\n\n$source"
}
