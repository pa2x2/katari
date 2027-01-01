package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import eu.kanade.presentation.entry.components.MergeEditorSheet
import eu.kanade.presentation.entry.components.MergeTargetPickerSheet
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Shows [flow]'s picker and merge sheet, and says in [snackbarHostState] when the library has nothing to merge with or
 * the titles can't be merged any more.
 */
@Composable
fun MergeWithSheets(
    flow: MergeWithFlow,
    snackbarHostState: SnackbarHostState,
) {
    val nothingToMergeMessage = stringResource(MR.strings.merge_target_picker_none)
    LaunchedEffect(flow) {
        flow.nothingToMerge.collect { snackbarHostState.showSnackbar(nothingToMergeMessage) }
    }
    val lapsedMessage = stringResource(MR.strings.merge_not_saved_changed)
    LaunchedEffect(flow) {
        flow.lapsed.collect { snackbarHostState.showSnackbar(lapsedMessage, duration = SnackbarDuration.Long) }
    }
    val current by flow.sheet.collectAsStateWithLifecycle()
    when (val sheet = current) {
        null -> {}
        is MergeWithSheet.SelectTarget -> {
            MergeTargetPickerSheet(
                title = stringResource(MR.strings.action_merge_with),
                subtitle = joinToLine(sheet.entry.displayTitle, sheet.sourceName),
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
                confirmLabel = stringResource(MR.strings.action_merge),
                edit = sheet.edit,
                onEditChange = flow::update,
                onConfirm = flow::confirm,
                onDismissRequest = flow::dismiss,
            )
        }
    }
}
