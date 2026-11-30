package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.feedback.SnackbarHostState
import eu.kanade.presentation.entry.components.MergeEditorSheet
import eu.kanade.presentation.entry.components.MergeTargetPickerSheet
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Shows [flow]'s picker and merge sheet, and says in [snackbarHostState] when the library has nothing to merge with. */
@Composable
fun MergeWithSheets(
    flow: MergeWithFlow,
    snackbarHostState: SnackbarHostState,
) {
    val nothingToMergeMessage = stringResource(MR.strings.merge_target_picker_none)
    LaunchedEffect(flow) {
        flow.nothingToMerge.collect { snackbarHostState.showSnackbar(nothingToMergeMessage) }
    }
    val current by flow.sheet.collectAsStateWithLifecycle()
    when (val sheet = current) {
        null -> {}
        is MergeWithSheet.SelectTarget -> {
            MergeTargetPickerSheet(
                title = stringResource(MR.strings.action_merge_with),
                subtitle = "${sheet.entry.displayTitle} · ${sheet.sourceName}",
                entryType = sheet.entry.type,
                query = sheet.query,
                likely = sheet.visibleLikely?.toImmutableList(),
                others = sheet.visibleOthers.toImmutableList(),
                onDismissRequest = flow::dismiss,
                onQueryChange = flow::updateQuery,
                onSelectTarget = flow::selectTarget,
            )
        }
        is MergeWithSheet.Edit -> {
            MergeEditorSheet(
                title = stringResource(MR.strings.action_merge),
                confirmText = stringResource(MR.strings.action_merge),
                entries = sheet.entries,
                targetId = sheet.targetId,
                targetLocked = sheet.targetLocked,
                lock = sheet.lock,
                removableIds = sheet.removedIds,
                libraryRemovalIds = sheet.libraryRemovalIds,
                confirmEnabled = sheet.enabled,
                onDismissRequest = flow::dismiss,
                onMove = flow::moveEntry,
                onSelectTarget = flow::setRoot,
                onToggleRemove = flow::toggleRemoval,
                onToggleLibraryRemove = flow::toggleLibraryRemoval,
                onConfirm = flow::confirm,
            )
        }
    }
}
