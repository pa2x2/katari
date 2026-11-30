package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.entry.components.ManageMergeSheet
import eu.kanade.presentation.entry.components.MergedTitlesSheet

/**
 * Shows [model]'s merge sheet. [onOpenEntry] opens an entry: a title of this merge on its own, the Root included, and
 * another merge's entry as its merged entry.
 */
@Composable
fun EntryMergeSheets(
    model: EntryMergeModel,
    onOpenEntry: (entryId: Long, bypassMerge: Boolean) -> Unit,
) {
    val current by model.sheet.collectAsStateWithLifecycle()
    val onDismissMergeSheet = { model.dismiss() }
    when (val sheet = current) {
        null -> {}
        is EntryMergeSheet.Titles -> {
            MergedTitlesSheet(
                entryTitle = sheet.entryTitle,
                entryType = sheet.entryType,
                targetId = sheet.targetId,
                titles = sheet.titles,
                onOpenTitle = { titleId ->
                    model.dismiss()
                    onOpenEntry(titleId, true)
                },
                onManageMerge = model::showManageSheet,
                onDismissRequest = onDismissMergeSheet,
            )
        }
        is EntryMergeSheet.Manage -> {
            ManageMergeSheet(
                targetId = sheet.targetId,
                targetLocked = sheet.targetLocked,
                lock = sheet.lock,
                members = sheet.members,
                removableIds = sheet.removableIds,
                libraryRemovalIds = sheet.libraryRemovalIds,
                onDismissRequest = onDismissMergeSheet,
                onMove = model::reorderMembers,
                onSaveOrder = model::saveOrder,
                onOpenManga = { entryIdToOpen ->
                    model.dismiss()
                    onOpenEntry(entryIdToOpen, true)
                },
                onSelectTarget = model::setManageTarget,
                onToggleRemoveMember = model::toggleMemberRemoval,
                onToggleRemoveMemberFromLibrary = model::toggleMemberLibraryRemoval,
                onRemoveMembers = model::removeMembers,
                onUnmergeAll = model::unmergeAll,
                movingHereIds = sheet.movingHereIds,
                onToggleMoveHere = model::toggleMoveHere,
                onOpenHolder = { holderId ->
                    model.dismiss()
                    onOpenEntry(holderId, false)
                },
            )
        }
    }
}
