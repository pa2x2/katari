package eu.kanade.presentation.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.icons.materialsymbols.rounded.Group
import app.katari.icons.materialsymbols.rounded.Language
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.SortRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.list.TriStateRow
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.sheet.SheetBackdrop
import app.katari.presentation.kit.sheet.TabbedSheet
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.DataSyncHeader
import app.katari.sync.ui.choice.DataSyncMark
import app.katari.sync.ui.choice.MenuSyncHeader
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryChapterSettingsDialog(
    onDismissRequest: () -> Unit,
    entry: Entry? = null,
    /** How a merged entry's titles relate; null when its kind can't be picked, as for a single title. */
    mergeKind: MergeKind? = null,
    onMergeKindChanged: (MergeKind) -> Unit = {},
    onDownloadFilterChanged: (TriState) -> Unit,
    onUnreadFilterChanged: (TriState) -> Unit,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    /** Null when no chapter of the entry is filler, which hides the row. */
    onFillerFilterChanged: ((TriState) -> Unit)?,
    /** Null when no chapter of the entry is locked at its source, which hides the row. */
    onLockedFilterChanged: ((TriState) -> Unit)?,
    hiddenScanlatorCount: Int,
    onScanlatorFilterClicked: (() -> Unit)?,
    languageFilterActive: Boolean,
    /** Null when the entry's chapters are in one language. */
    onLanguageFilterClicked: (() -> Unit)?,
    onSortModeChanged: (Long) -> Unit,
    onDisplayModeChanged: (Long) -> Unit,
    /** Null when no chapter of the entry has a preview or summary, which hides the switch. */
    onShowChapterPreviewsChanged: ((Boolean) -> Unit)?,
    onSetAsDefault: (applyToExisting: Boolean) -> Unit,
    onResetToDefault: () -> Unit,
) {
    val presentation = entry?.type.entryTypePresentation()
    var showSetAsDefaultDialog by rememberSaveable { mutableStateOf(false) }
    if (showSetAsDefaultDialog) {
        SetAsDefaultDialog(
            presentation = presentation,
            onDismissRequest = { showSetAsDefaultDialog = false },
            onConfirmed = onSetAsDefault,
        )
    }

    val libraryPreferences = LocalAppUiGraph.current.libraryPreferences
    val downloadedOnly = remember { libraryPreferences.downloadedOnly.get() }
    val filters = entry?.let { EntryChapterFilters(it, downloadedOnly) }

    TabbedSheet(
        onDismissRequest = onDismissRequest,
        backdrop = SheetBackdrop.Light,
        tabs = EntryChapterSettingsTab.entries,
        tabTitle = { stringResource(it.title) },
        menu = { closeMenu ->
            DropdownMenuItem(
                label = stringResource(presentation.setSettingsAsDefaultLabel),
                onClick = {
                    showSetAsDefaultDialog = true
                    closeMenu()
                },
                icon = MaterialSymbols.Rounded.CheckCircle,
            )
            DropdownMenuItem(
                label = stringResource(MR.strings.action_reset),
                onClick = {
                    onResetToDefault()
                    closeMenu()
                },
                icon = MaterialSymbols.Rounded.RestartAlt,
            )
        },
    ) { tab ->
        when (tab) {
            EntryChapterSettingsTab.Filter -> {
                DataSyncHeader(DataGroup.TITLE_CHOICES)
                FilterPage(
                    downloadFilter = filters?.downloaded ?: TriState.DISABLED,
                    onDownloadFilterChanged = onDownloadFilterChanged
                        .takeUnless { downloadedOnly },
                    unreadFilter = filters?.unread ?: TriState.DISABLED,
                    onUnreadFilterChanged = onUnreadFilterChanged,
                    bookmarkedFilter = filters?.bookmarked ?: TriState.DISABLED,
                    onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                    fillerFilter = filters?.filler ?: TriState.DISABLED,
                    onFillerFilterChanged = onFillerFilterChanged,
                    fillerLabel = presentation.fillerChildLabel,
                    lockedFilter = filters?.locked ?: TriState.DISABLED,
                    onLockedFilterChanged = onLockedFilterChanged,
                    hiddenScanlatorCount = hiddenScanlatorCount,
                    onScanlatorFilterClicked = onScanlatorFilterClicked,
                    languageFilterActive = languageFilterActive,
                    onLanguageFilterClicked = onLanguageFilterClicked,
                    scanlatorLabel = presentation.scanlatorLabel,
                    unconsumedFilterLabel = presentation.filterUnconsumedLabel,
                )
            }
            EntryChapterSettingsTab.Sort -> {
                DataSyncHeader(DataGroup.TITLE_CHOICES)
                SortPage(
                    presentation = presentation,
                    sortingMode = entry?.sorting ?: 0,
                    sortDescending = entry?.sortDescending() ?: false,
                    onItemSelected = onSortModeChanged,
                )
            }
            EntryChapterSettingsTab.Display -> {
                DisplayPage(
                    presentation = presentation,
                    mergeKind = mergeKind,
                    onMergeKindChanged = onMergeKindChanged,
                    displayMode = entry?.displayMode ?: 0,
                    onItemSelected = onDisplayModeChanged,
                    showChapterPreviews = entry?.showsChapterPreviews ?: true,
                    onShowChapterPreviewsChanged = onShowChapterPreviewsChanged,
                )
            }
        }
    }
}

private enum class EntryChapterSettingsTab(val title: dev.icerock.moko.resources.StringResource) {
    Filter(MR.strings.action_filter),
    Sort(MR.strings.action_sort),
    Display(MR.strings.action_display),
}

@Composable
private fun ColumnScope.FilterPage(
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    unreadFilter: TriState,
    onUnreadFilterChanged: (TriState) -> Unit,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    fillerFilter: TriState,
    onFillerFilterChanged: ((TriState) -> Unit)?,
    fillerLabel: dev.icerock.moko.resources.StringResource,
    lockedFilter: TriState,
    onLockedFilterChanged: ((TriState) -> Unit)?,
    hiddenScanlatorCount: Int,
    onScanlatorFilterClicked: (() -> Unit)?,
    languageFilterActive: Boolean,
    onLanguageFilterClicked: (() -> Unit)?,
    scanlatorLabel: dev.icerock.moko.resources.StringResource,
    unconsumedFilterLabel: dev.icerock.moko.resources.StringResource,
) {
    RowGroup {
        row {
            TriStateRow(
                title = stringResource(MR.strings.label_downloaded),
                state = downloadFilter,
                onStateChange = onDownloadFilterChanged,
            )
        }
        row {
            TriStateRow(
                title = stringResource(unconsumedFilterLabel),
                state = unreadFilter,
                onStateChange = onUnreadFilterChanged,
            )
        }
        row {
            TriStateRow(
                title = stringResource(MR.strings.action_filter_bookmarked),
                state = bookmarkedFilter,
                onStateChange = onBookmarkedFilterChanged,
            )
        }
        if (onFillerFilterChanged != null) {
            row {
                TriStateRow(
                    title = stringResource(fillerLabel),
                    state = fillerFilter,
                    onStateChange = onFillerFilterChanged,
                )
            }
        }
        if (onLockedFilterChanged != null) {
            row {
                TriStateRow(
                    title = stringResource(MR.strings.action_filter_locked),
                    state = lockedFilter,
                    onStateChange = onLockedFilterChanged,
                )
            }
        }
        if (onScanlatorFilterClicked != null) {
            row {
                ExclusionFilterItem(
                    title = stringResource(scanlatorLabel),
                    icon = MaterialSymbols.Rounded.Group,
                    active = hiddenScanlatorCount > 0,
                    subtitle = if (hiddenScanlatorCount > 0) {
                        pluralStringResource(MR.plurals.scanlators_hidden, hiddenScanlatorCount, hiddenScanlatorCount)
                    } else {
                        null
                    },
                    onClick = onScanlatorFilterClicked,
                )
            }
        }
        if (onLanguageFilterClicked != null) {
            row {
                ExclusionFilterItem(
                    title = stringResource(MR.strings.languages),
                    icon = MaterialSymbols.Rounded.Language,
                    active = languageFilterActive,
                    onClick = onLanguageFilterClicked,
                )
            }
        }
    }
}

@Composable
private fun ExclusionFilterItem(
    title: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        leading = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tone = if (active) ContentTone.Active else ContentTone.Inherit,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun ColumnScope.SortPage(
    presentation: EntryTypePresentation,
    sortingMode: Long,
    sortDescending: Boolean,
    onItemSelected: (Long) -> Unit,
) {
    val options = listOf(
        MR.strings.sort_by_source to Entry.CHAPTER_SORTING_SOURCE,
        presentation.downloadNumberSortLabel to Entry.CHAPTER_SORTING_NUMBER,
        MR.strings.action_order_by_upload_date to Entry.CHAPTER_SORTING_UPLOAD_DATE,
        MR.strings.action_sort_alpha to Entry.CHAPTER_SORTING_ALPHABET,
    )
    RowGroup {
        options.forEach { (titleRes, mode) ->
            row(key = mode) {
                SortRow(
                    title = stringResource(titleRes),
                    descending = sortDescending.takeIf { sortingMode == mode },
                    onClick = { onItemSelected(mode) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.DisplayPage(
    presentation: EntryTypePresentation,
    mergeKind: MergeKind?,
    onMergeKindChanged: (MergeKind) -> Unit,
    displayMode: Long,
    onItemSelected: (Long) -> Unit,
    showChapterPreviews: Boolean,
    onShowChapterPreviewsChanged: ((Boolean) -> Unit)?,
) {
    if (mergeKind != null) {
        RowGroupHeader(stringResource(MR.strings.merge_kind_title))
        RowGroup {
            listOf(
                Triple(MergeKind.VERSIONS, MR.strings.merge_kind_versions, presentation.merge.versionsSummary),
                Triple(MergeKind.PARTS, MR.strings.merge_kind_parts, MR.strings.merge_kind_parts_summary),
            ).forEach { (kind, title, summary) ->
                row(key = kind) {
                    ChoiceRow(
                        title = stringResource(title),
                        subtitle = stringResource(summary),
                        selected = mergeKind == kind,
                        onClick = { onMergeKindChanged(kind) },
                    )
                }
            }
        }
        RowGroupGap()
    }
    val options = listOf(
        MR.strings.show_title to Entry.CHAPTER_DISPLAY_NAME,
        presentation.childNumberSettingLabel to Entry.CHAPTER_DISPLAY_NUMBER,
    )
    RowGroupHeader(
        text = stringResource(presentation.childNameSettingTitle),
        trailing = { DataSyncMark(DataGroup.TITLE_CHOICES) },
    )
    RowGroup {
        options.forEach { (titleRes, mode) ->
            row(key = mode) {
                ChoiceRow(
                    title = stringResource(titleRes),
                    selected = displayMode == mode,
                    onClick = { onItemSelected(mode) },
                )
            }
        }
    }
    if (onShowChapterPreviewsChanged != null) {
        RowGroupGap()
        RowGroup {
            row {
                ToggleRow(
                    title = stringResource(MR.strings.chapter_previews_and_summaries),
                    checked = showChapterPreviews,
                    onCheckedChange = onShowChapterPreviewsChanged,
                )
            }
        }
    }
}

@Composable
private fun SetAsDefaultDialog(
    presentation: EntryTypePresentation,
    onDismissRequest: () -> Unit,
    onConfirmed: (optionalChecked: Boolean) -> Unit,
) {
    var optionalChecked by rememberSaveable { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(presentation.settingsTitle),
        confirm = DialogAction(stringResource(presentation.setSettingsAsDefaultLabel), onClick = {
            onConfirmed(optionalChecked)
            onDismissRequest()
        }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            Text(text = stringResource(presentation.confirmSetSettingsAsDefaultLabel))
            CheckRow(
                title = stringResource(presentation.alsoSetSettingsForLibraryLabel),
                checked = optionalChecked,
                onCheckedChange = { optionalChecked = it },
            )
            MenuSyncHeader(MenuSettings.CHAPTER_LIST_DEFAULTS)
        }
    }
}
