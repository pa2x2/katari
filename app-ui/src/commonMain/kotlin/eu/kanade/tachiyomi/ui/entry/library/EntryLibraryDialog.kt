package eu.kanade.tachiyomi.ui.entry.library

import eu.kanade.presentation.library.LibraryRemoval
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry

sealed interface EntryLibraryDialog {
    data class ChangeCategory(
        val entry: Entry,
        val initialSelection: List<CheckboxState<Category>>,
        val added: Category? = null,
    ) : EntryLibraryDialog

    data class DuplicateEntry(val entry: Entry, val duplicates: List<DuplicateEntryCandidate>) : EntryLibraryDialog

    data class Migrate(val target: Entry, val current: Entry) : EntryLibraryDialog

    data class RemoveFromLibrary(val removal: LibraryRemoval) : EntryLibraryDialog

    data class SetFetchInterval(val entry: Entry) : EntryLibraryDialog
}
