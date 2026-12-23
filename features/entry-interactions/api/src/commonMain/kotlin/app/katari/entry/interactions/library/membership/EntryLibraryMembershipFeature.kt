package app.katari.entry.interactions.library.membership

import app.katari.entry.interactions.lifecycle.EntryLifecycleConsequenceFailure
import app.katari.entry.interactions.merge.EntryMergeLockedMember
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry

/** The single application-facing boundary for adding Entries to or removing Entries from the Library. */
interface EntryLibraryMembershipFeature {
    suspend fun add(request: EntryLibraryAddRequest): EntryLibraryAddResult

    /** What the person is asked before [entries] leave the library. */
    suspend fun askRemoval(entries: List<Entry>): EntryLibraryRemovalQuestion

    /**
     * Takes the titles of [question] out of the library, with their downloads when [removeDownloads]. That answer only
     * counts, and the next question only starts with it, where there was something downloaded to ask about.
     */
    suspend fun remove(question: EntryLibraryRemovalQuestion, removeDownloads: Boolean): EntryLibraryRemovalResult
}

/**
 * @property entries every title that leaves, those of a merged entry included.
 * @property downloadedChapters how many downloaded chapters could be deleted with them; one a title in another
 * profile's library also has isn't among them, as it stays.
 * @property removeDownloads whether deleting those is picked to begin with.
 */
data class EntryLibraryRemovalQuestion(
    val entries: List<Entry>,
    val downloadedChapters: Int,
    val removeDownloads: Boolean,
)

data class EntryLibraryAddRequest(
    val entry: Entry,
    val duplicatePolicy: EntryLibraryDuplicatePolicy = EntryLibraryDuplicatePolicy.CHECK,
    val categorySelection: EntryLibraryCategorySelection = EntryLibraryCategorySelection.ResolveDefault,
)

enum class EntryLibraryDuplicatePolicy {
    CHECK,
    ALLOW,
}

sealed interface EntryLibraryCategorySelection {
    data object ResolveDefault : EntryLibraryCategorySelection

    data class Selected(
        val categoryIds: List<Long>,
    ) : EntryLibraryCategorySelection
}

sealed interface EntryLibraryAddResult {
    data class Added(
        val entry: Entry,
        val consequenceFailures: List<EntryLifecycleConsequenceFailure>,
    ) : EntryLibraryAddResult

    data class AlreadyInLibrary(
        val entry: Entry,
    ) : EntryLibraryAddResult

    data class DuplicateCandidates(
        val entry: Entry,
        val candidates: List<DuplicateEntryCandidate>,
    ) : EntryLibraryAddResult

    data class CategorySelectionRequired(
        val entry: Entry,
        val categories: List<Category>,
        val selectedCategoryIds: Set<Long>,
    ) : EntryLibraryAddResult

    data class Failed(
        val entry: Entry,
        val cause: Throwable,
    ) : EntryLibraryAddResult
}

sealed interface EntryLibraryRemovalResult {
    data object NoChange : EntryLibraryRemovalResult

    data class Removed(
        val entries: List<Entry>,
        val consequenceFailures: List<EntryLifecycleConsequenceFailure>,
    ) : EntryLibraryRemovalResult

    data class Failed(
        val entries: List<Entry>,
        val cause: Throwable,
    ) : EntryLibraryRemovalResult

    /** Nothing was removed: [members] come from their merged entry's source and can only leave with it. */
    data class LockedInMerge(
        val members: List<EntryMergeLockedMember>,
    ) : EntryLibraryRemovalResult
}
