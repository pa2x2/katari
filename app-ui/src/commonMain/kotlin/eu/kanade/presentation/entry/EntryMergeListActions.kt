package eu.kanade.presentation.entry

import androidx.compose.runtime.Immutable

/** What a merged entry's chapter list does beyond a single title's: its versions and titles. */
@Immutable
class EntryMergeListActions(
    /** Unfolds or folds the other titles' copies of a chapter in a versions merge, by the shown copy's ID. */
    val onToggleCopies: (Long) -> Unit,
    /** Unfolds or folds the versions header's list of titles. */
    val onToggleVersions: () -> Unit,
    /** Selects a parts merge title's chapters, or clears them when all are selected. */
    val onSelectTitle: (Long) -> Unit,
    /** Refreshes a title whose last refresh failed. */
    val onRetryTitle: (Long) -> Unit,
    /** Opens what a failed title's source needs of the person before it answers. */
    val onFixTitle: (Long) -> Unit,
    /** Opens a failed title's page in WebView; null where the app has none. */
    val onOpenTitleWebView: ((Long) -> Unit)?,
)
