package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.entry.components.MergeEditorSheet
import eu.kanade.presentation.entry.components.MergedTitlesSheet
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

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
            MergeEditorSheet(
                title = stringResource(MR.strings.action_manage_merge),
                confirmLabel = stringResource(MR.strings.action_save),
                edit = sheet.edit,
                onEditChange = model::updateManage,
                onConfirm = model::saveManage,
                onDismissRequest = onDismissMergeSheet,
                // Unmerging lets go of the titles a user added, so there is nothing to unmerge when the source supplies them all
                onUnmerge = model::unmergeAll.takeIf { sheet.edit.titles.any { !it.locked } },
                onOpenTitle = { titleId ->
                    model.dismiss()
                    onOpenEntry(titleId, true)
                },
                onOpenHolder = { holderId ->
                    model.dismiss()
                    onOpenEntry(holderId, false)
                },
            )
        }
    }
}
