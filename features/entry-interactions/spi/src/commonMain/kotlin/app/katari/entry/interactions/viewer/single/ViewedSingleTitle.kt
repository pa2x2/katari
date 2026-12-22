package app.katari.entry.interactions.viewer.single

import app.katari.entry.interactions.library.membership.EntryLibraryAddRequest
import app.katari.entry.interactions.library.membership.EntryLibraryAddResult
import app.katari.entry.interactions.library.membership.EntryLibraryCategorySelection
import app.katari.entry.interactions.library.membership.EntryLibraryDuplicatePolicy
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.IsSingleTitle
import tachiyomi.domain.entry.model.Entry

/**
 * The title a viewer shows while that is always one chapter. The viewer then names no chapter and offers no way to
 * others, and adds the title to the library itself, as its details page may never have been open.
 */
class ViewedSingleTitle internal constructor(
    private val getEntry: GetEntry,
    private val isSingleTitle: IsSingleTitle,
    private val libraryMembership: EntryLibraryMembershipFeature,
    private val scope: CoroutineScope,
) {
    private val mutableTitle = MutableStateFlow<Entry?>(null)
    private val mutableQuestion = MutableStateFlow<LibraryQuestion?>(null)
    private var follow: Job? = null

    /** The title as it is stored now; null while the viewer shows a series. */
    val title: StateFlow<Entry?> = mutableTitle

    /** What adding or removing the title waits for the person to answer. */
    val question: StateFlow<LibraryQuestion?> = mutableQuestion

    /**
     * Takes up the [entry] the viewer opens and returns whether it is a single title. The viewer calls it before it
     * shows the entry, so nothing meant for a series shows first.
     */
    suspend fun open(entry: Entry): Boolean {
        val single = isSingleTitle.await(entry)
        if (mutableTitle.value?.id == entry.id && single) return true
        follow?.cancel()
        mutableTitle.value = entry.takeIf { single }
        if (single) follow = scope.launch { getEntry.subscribe(entry.id).collect { mutableTitle.value = it } }
        return single
    }

    /** Adds the title to the library, or asks before it leaves. */
    fun toggleLibrary() {
        val entry = title.value ?: return
        if (entry.favorite) {
            mutableQuestion.value = LibraryQuestion.Remove(entry)
        } else {
            add(EntryLibraryAddRequest(entry))
        }
    }

    fun addDespiteDuplicates(entry: Entry) {
        add(EntryLibraryAddRequest(entry, duplicatePolicy = EntryLibraryDuplicatePolicy.ALLOW))
    }

    fun addToCategories(entry: Entry, categoryIds: List<Long>) {
        add(
            EntryLibraryAddRequest(
                entry = entry,
                duplicatePolicy = EntryLibraryDuplicatePolicy.ALLOW,
                categorySelection = EntryLibraryCategorySelection.Selected(categoryIds),
            ),
        )
    }

    fun remove(entry: Entry) {
        scope.launch {
            val result = libraryMembership.remove(listOf(entry))
            if (result is EntryLibraryRemovalResult.Failed) logcat(LogPriority.ERROR, result.cause)
        }
    }

    fun dismissQuestion() {
        mutableQuestion.value = null
    }

    private fun add(request: EntryLibraryAddRequest) {
        scope.launch {
            when (val result = libraryMembership.add(request)) {
                is EntryLibraryAddResult.DuplicateCandidates ->
                    mutableQuestion.value =
                        LibraryQuestion.Duplicates(result.entry, result.candidates.map { it.entry.displayTitle })
                is EntryLibraryAddResult.CategorySelectionRequired ->
                    mutableQuestion.value =
                        LibraryQuestion.Categories(result.entry, result.categories, result.selectedCategoryIds)
                is EntryLibraryAddResult.Failed -> logcat(LogPriority.ERROR, result.cause)
                is EntryLibraryAddResult.Added,
                is EntryLibraryAddResult.AlreadyInLibrary,
                -> Unit
            }
        }
    }

    sealed interface LibraryQuestion {
        val entry: Entry

        data class Categories(
            override val entry: Entry,
            val categories: List<Category>,
            val selectedIds: Set<Long>,
        ) : LibraryQuestion

        /** [titles] in the library that may be the same work. */
        data class Duplicates(override val entry: Entry, val titles: List<String>) : LibraryQuestion

        data class Remove(override val entry: Entry) : LibraryQuestion
    }
}
