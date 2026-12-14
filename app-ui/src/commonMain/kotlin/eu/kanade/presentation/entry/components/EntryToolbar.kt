package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.CallMerge
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.Deselect
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.EditNote
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.EntryDownloadElsewhere
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryToolbar(
    title: String,
    hasFilters: Boolean,
    navigateUp: () -> Unit,
    onClickFilter: () -> Unit,
    onClickShare: (() -> Unit)?,
    onClickDownload: ((DownloadAction) -> Unit)?,
    bookmarkedDownloadsSupported: Boolean,
    downloadElsewhere: EntryDownloadElsewhere?,
    onClickEditCategory: (() -> Unit)?,
    onClickEditDisplayName: (() -> Unit)?,
    onClickManageMerge: (() -> Unit)?,
    onClickRefresh: () -> Unit,
    onClickMigrate: (() -> Unit)?,
    onClickRelatedEntries: (() -> Unit)?,
    onClickEditNotes: () -> Unit,
    modifier: Modifier = Modifier,
    entryType: EntryType? = null,

    // For action mode
    actionModeCounter: Int,
    onCancelActionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,

    titleAlphaProvider: () -> Float,
    backgroundAlphaProvider: () -> Float,
) {
    val isActionMode = actionModeCounter > 0
    AppBar(
        titleContent = {
            if (isActionMode) {
                AppBarTitle(actionModeCounter.toString())
            } else {
                AppBarTitle(title, modifier = Modifier.alpha(titleAlphaProvider()))
            }
        },
        modifier = modifier,
        containerAlpha = backgroundAlphaProvider,
        navigateUp = navigateUp,
        actions = {
            var downloadExpanded by remember { mutableStateOf(false) }
            val downloadAnchor = rememberPopoverAnchor()
            val filterTone = if (hasFilters) ContentTone.Active else ContentTone.Inherit
            AppBarActions(
                actions = buildList {
                    if (isActionMode) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = MaterialSymbols.Rounded.SelectAll,
                                onClick = onSelectAll,
                            ),
                        )
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = MaterialSymbols.Rounded.Deselect,
                                onClick = onInvertSelection,
                            ),
                        )
                        return@buildList
                    }
                    if (onClickDownload != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_download),
                                icon = MaterialSymbols.Rounded.Download,
                                onClick = { downloadExpanded = !downloadExpanded },
                                menu = {
                                    DownloadDropdownMenu(
                                        expanded = downloadExpanded,
                                        onDismissRequest = { downloadExpanded = false },
                                        onDownloadClicked = onClickDownload,
                                        bookmarkedDownloadsSupported = bookmarkedDownloadsSupported,
                                        presentation = entryType.entryTypePresentation(),
                                        downloadElsewhere = downloadElsewhere,
                                        anchor = downloadAnchor,
                                    )
                                },
                                anchor = downloadAnchor,
                            ),
                        )
                    }
                    add(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_filter),
                            icon = MaterialSymbols.Rounded.FilterList,
                            tone = filterTone,
                            onClick = onClickFilter,
                        ),
                    )
                    add(refreshAppBarAction(onClick = onClickRefresh))
                    if (onClickEditCategory != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_edit_categories),
                                onClick = onClickEditCategory,
                                icon = MaterialSymbols.AutoMirroredRounded.Label,
                                group = 1,
                            ),
                        )
                    }
                    if (onClickEditDisplayName != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_set_display_name),
                                onClick = onClickEditDisplayName,
                                icon = MaterialSymbols.Rounded.Edit,
                                group = 1,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_notes),
                            onClick = onClickEditNotes,
                            icon = MaterialSymbols.Rounded.EditNote,
                            group = 1,
                        ),
                    )
                    if (onClickManageMerge != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_manage_merge),
                                onClick = onClickManageMerge,
                                icon = MaterialSymbols.AutoMirroredRounded.CallMerge,
                                group = 2,
                            ),
                        )
                    }
                    if (onClickMigrate != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_migrate),
                                onClick = onClickMigrate,
                                icon = MaterialSymbols.Rounded.SwapHoriz,
                                group = 2,
                            ),
                        )
                    }
                    if (onClickRelatedEntries != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.related_entries),
                                onClick = onClickRelatedEntries,
                                icon = MaterialSymbols.Rounded.Explore,
                                group = 3,
                            ),
                        )
                    }
                    if (onClickShare != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_share),
                                onClick = onClickShare,
                                icon = MaterialSymbols.Rounded.Share,
                                group = 3,
                            ),
                        )
                    }
                },
            )
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
    )
}
