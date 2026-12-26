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
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CloudDownload
import app.katari.icons.materialsymbols.rounded.Deselect
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.EditNote
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.theme.ContentTone
import app.katari.sync.ui.localsource.TitleFilesKept
import app.katari.sync.ui.localsource.TitleServerChoice
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.EntryDownloadElsewhere
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryToolbar(
    title: String,
    navigateUp: () -> Unit,
    onClickShare: (() -> Unit)?,
    onClickDownload: ((DownloadAction) -> Unit)?,
    bookmarkedDownloadsSupported: Boolean,
    downloadElsewhere: EntryDownloadElsewhere?,
    onClickEditCategory: (() -> Unit)?,
    onClickEditDisplayName: (() -> Unit)?,
    onClickManageMerge: (() -> Unit)?,
    onClickRefresh: () -> Unit,
    onClickMigrate: (() -> Unit)?,
    onClickEditNotes: () -> Unit,
    serverChoice: TitleServerChoice?,
    filesKept: TitleFilesKept?,
    modifier: Modifier = Modifier,
    entryType: EntryType? = null,
    hasFilters: Boolean = false,
    onClickFilter: (() -> Unit)? = null,
    onClickMergeWith: (() -> Unit)? = null,
    /** Whether the only chapter of a title with one is finished, which [onMarkRead] changes. */
    isRead: Boolean = false,
    onMarkRead: ((Boolean) -> Unit)? = null,

    // For action mode
    actionModeCounter: Int = 0,
    onCancelActionMode: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onInvertSelection: () -> Unit = {},

    titleAlphaProvider: () -> Float,
    backgroundAlphaProvider: () -> Float,
) {
    val isActionMode = actionModeCounter > 0
    AppBar(
        titleContent = {
            if (isActionMode) {
                AppBarTitle(stringResource(MR.strings.selected_count, actionModeCounter))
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
                    if (onClickFilter != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_filter),
                                icon = MaterialSymbols.Rounded.FilterList,
                                tone = filterTone,
                                onClick = onClickFilter,
                            ),
                        )
                    }
                    add(refreshAppBarAction(onClick = onClickRefresh))
                    if (onMarkRead != null) {
                        val presentation = entryType.entryTypePresentation()
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(
                                    if (isRead) {
                                        presentation.markAsUnconsumedLabel
                                    } else {
                                        presentation.markAsConsumedLabel
                                    },
                                ),
                                onClick = { onMarkRead(!isRead) },
                                icon = if (isRead) {
                                    MaterialSymbols.Rounded.RemoveDone
                                } else {
                                    MaterialSymbols.Rounded.Check
                                },
                                group = 0,
                            ),
                        )
                    }
                    if (onClickEditCategory != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_move_category),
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
                    if (onClickMergeWith != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_merge_with),
                                onClick = onClickMergeWith,
                                icon = EntryActionIcons.merge,
                                group = 2,
                            ),
                        )
                    }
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
                    if (serverChoice != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.sync_local_title_keep_on_server),
                                onClick = serverChoice.onKeepOnServer,
                                icon = MaterialSymbols.Rounded.CloudDone,
                                group = 3,
                                selected = serverChoice.keepsOnServer,
                            ),
                        )
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.sync_local_title_keep_here),
                                onClick = serverChoice.onKeepHere,
                                icon = MaterialSymbols.Rounded.Lock,
                                group = 3,
                                selected = !serverChoice.keepsOnServer,
                            ),
                        )
                    }
                    if (filesKept != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.sync_local_title_keep_files),
                                onClick = { filesKept.onChange(!filesKept.keepsFiles) },
                                icon = MaterialSymbols.Rounded.CloudDownload,
                                group = 3,
                                selected = filesKept.keepsFiles,
                            ),
                        )
                    }
                    if (onClickShare != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_share),
                                onClick = onClickShare,
                                icon = MaterialSymbols.Rounded.Share,
                                group = 4,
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
