package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogViewModel
import eu.kanade.tachiyomi.ui.browse.catalog.hasUnappliedFilterChanges
import eu.kanade.tachiyomi.ui.browse.source.browse.SourceFilterDialog
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.SourceFilterPresetActions
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.displayName
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun FeedPresetRepairNotice(onRepair: () -> Unit) {
    Column(Modifier.padding(horizontal = KatariTheme.spacing.contentInset)) {
        Text(stringResource(MR.strings.filter_feed_repair), role = TextRole.Body)
        Button(label = stringResource(MR.strings.filter_repair_title), onClick = onRepair, style = ButtonStyle.Text)
    }
}

/** The feed's filters, saved into its preset; a change starts the feed over, so saving one asks first. */
@Composable
internal fun FeedFilterSheet(viewModel: CatalogViewModel, state: CatalogViewModel.State) {
    var confirmingSave by rememberSaveable { mutableStateOf(false) }
    SourceFilterDialog(
        onDismissRequest = viewModel::dismissDialog,
        filters = state.filters,
        defaultFilters = state.defaultFilters,
        filterRevision = state.filterRevision,
        presetActions = viewModel.draftCustomPreset()?.let {
            SourceFilterPresetActions(
                presets = emptyList(),
                currentPresetId = it.id,
                currentPresetName = it.displayName(),
            )
        },
        onReset = viewModel::resetFilters,
        onResetGroup = viewModel::resetFilterGroup,
        pendingFilterEdits = state.pendingFilterEdits,
        draftQuery = state.draftSearchQuery,
        onEditPagedItem = viewModel::editPagedFilterItem,
        // The feed's own listing is its preset, so a draft that differs from the listing changes the preset
        onFilter = {
            confirmingSave = state.hasUnappliedFilterChanges
            !confirmingSave
        },
        applyLabel = stringResource(MR.strings.action_save),
        repairIssues = state.repairIssues,
        repairNeedsSave = state.repairNeedsSave,
        onResolveIssue = viewModel::resolvePresetIssue,
        onSaveRepair = viewModel::saveDraftToPreset,
        onUpdate = viewModel::setFilters,
        onRequestSuggestions = viewModel::filterSuggestions,
        onRequestPagedFilterItems = viewModel::pagedFilterItems,
        onRequestPagedFilterNavigation = viewModel::pagedFilterNavigation,
        pagedFilterBrowseSession = viewModel::pagedFilterBrowseSession,
    )
    if (confirmingSave) {
        ConfirmDialog(
            title = stringResource(MR.strings.browse_feed_save_filters_title),
            text = stringResource(MR.strings.browse_feed_save_filters_summary),
            confirmLabel = stringResource(MR.strings.action_save),
            onConfirm = {
                confirmingSave = false
                viewModel.saveDraftToPreset()
                viewModel.dismissDialog()
            },
            onDismissRequest = { confirmingSave = false },
        )
    }
}
