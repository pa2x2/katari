package app.katari.entry.interactions.merge

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry

/** Purpose-specific projection for Merge editors. It is not a reusable membership query. */
data class EntryMergeEditorProjection(
    val editReference: EntryMergeEditReference,
    val profileId: Long,
    val type: EntryType,
    val entries: List<EntryMergeEditorEntry>,
    val target: EntryMergeEditorEntryReference,
    val targetLocked: Boolean,
    /** The title the merged entry's name, notes and settings came from: its first main title, whichever is now. */
    val owner: EntryMergeEditorEntryReference = target,
    /** Titles the merged entry's source lists that belong to another merge, so this one doesn't hold them. */
    val takenEntries: List<EntryMergeTakenEntry> = emptyList(),
)

/** A title a merged entry's source lists that another merge holds. */
data class EntryMergeTakenEntry(
    val entry: Entry,
    /** The entry whose merge holds [entry]: its merged entry. */
    val holder: Entry,
    /** How many titles [holder]'s merge has, [entry] among them. */
    val holderTitleCount: Int,
)

data class EntryMergeEditorEntry(
    val reference: EntryMergeEditorEntryReference,
    val entry: Entry,
    val origin: EntryMergeEditorEntryOrigin,
    val removable: Boolean,
    val removableFromLibrary: Boolean,
    /** Supplied by the merged entry's source: it can't be removed, and only the source changes its order. */
    val locked: Boolean = false,
    /** Supplied by the merged entry's source before, which lists it no longer; it stays until a user removes it. */
    val unlisted: Boolean = false,
)

/**
 * Opaque identity for one row in a Merge editor.
 *
 * A row may represent an Entry that will only be materialized when the edit commits, so a database ID is not a valid
 * editor identity. Callers preserve and return these references without interpreting them.
 */
interface EntryMergeEditorEntryReference

enum class EntryMergeEditorEntryOrigin {
    SELECTED,
    EXISTING_MEMBER,
    NEW_MEMBER,
}
