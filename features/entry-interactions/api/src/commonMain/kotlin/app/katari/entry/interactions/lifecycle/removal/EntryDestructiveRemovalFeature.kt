package app.katari.entry.interactions.lifecycle.removal

import app.katari.entry.interactions.lifecycle.EntryLifecycleConsequenceFailure
import tachiyomi.domain.entry.model.Entry

interface EntryDestructiveRemovalFeature {
    /**
     * False where the platform can't delete entries with what they own yet; what deletes entries, such as clearing
     * the database or deleting a profile, is then hidden, as [remove] fails for any entry.
     */
    val isOffered: Boolean

    suspend fun remove(entries: List<Entry>): EntryDestructiveRemovalResult

    /**
     * [remove] for a caller whose own transaction can still be rolled back: deletes only the rows, and returns what
     * removes the entries' covers and downloads, for the caller to run once its transaction has committed. Throws when
     * the rows can't go.
     */
    suspend fun removeRows(entries: List<Entry>): suspend () -> List<EntryLifecycleConsequenceFailure>
}

sealed interface EntryDestructiveRemovalResult {
    data object NoChange : EntryDestructiveRemovalResult

    data class Removed(
        val entries: List<Entry>,
        val failures: List<EntryLifecycleConsequenceFailure>,
    ) : EntryDestructiveRemovalResult

    data class Failed(
        val entries: List<Entry>,
        val cause: Throwable,
    ) : EntryDestructiveRemovalResult
}
