package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.entry.interactions.download.EntryDownloadOptionGroup
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/** Asks how to download [selectedCount] episodes, showing about how much they take and how much room there is. */
@Composable
fun EntryDownloadSettingsDialog(
    entryType: EntryType,
    selectedCount: Int,
    choices: EntryDownloadChoices?,
    onSelect: (groupKey: String, optionKey: String?) -> Unit,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    Sheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(
                title = stringResource(MR.strings.action_download),
                titleSuffix = { DataSyncMark(DataGroup.TITLE_CHOICES, TextRole.SheetTitle) },
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = KatariTheme.spacing.s),
            ) {
                if (selectedCount > 1) {
                    RowGroupNote(stringResource(MR.strings.download_apply_to_selected, selectedCount))
                }
                if (selectedCount >= 5 && choices != null && !choices.measuring && choices.sizeBytes == null) {
                    RowGroupNote(stringResource(MR.strings.download_storage_warning), tone = ContentTone.Error)
                }

                choices?.shownGroups?.forEach { group ->
                    DownloadChoiceGroup(
                        group = group,
                        selectedKey = choices.selections[group.key],
                        selectedCount = selectedCount,
                        onSelected = { selected -> onSelect(group.key, selected) },
                    )
                }
                if (choices?.reload?.failed == true) {
                    RowGroupNote(
                        stringResource(platformPresentation.pointer.downloadOptionsFailedLabel),
                        tone = ContentTone.Error,
                    )
                } else if (choices == null || choices.reload != null) {
                    LoadingIndicator(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(KatariTheme.spacing.l),
                    )
                }
            }

            choices?.takeIf { it.reload == null }?.let { DownloadSummary(entryType, selectedCount, it) }
            SheetActions(
                confirm = DialogAction(
                    label = stringResource(MR.strings.action_download),
                    onClick = onConfirm,
                    enabled = choices?.canDownload == true,
                ),
                dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
            )
        }
    }
}

/** "12 episodes · about 2.9 GB · 41 GB free" as far as it is known, or what is still to be picked. */
@Composable
private fun DownloadSummary(entryType: EntryType, selectedCount: Int, choices: EntryDownloadChoices) {
    val missing = choices.missingLabel
    val size = choices.sizeBytes?.let { shortFileSize(it * selectedCount) }
    val parts = listOfNotNull(
        pluralStringResource(entryType.entryTypePresentation().childCountPlural, selectedCount, selectedCount)
            .takeIf { selectedCount > 1 },
        size?.let {
            val amount = if (selectedCount > 1) MR.strings.about_amount else MR.strings.about_amount_start
            stringResource(amount, it)
        },
        choices.freeBytes?.let { stringResource(MR.strings.disk_space_free, shortFileSize(it)) },
    )
    Text(
        text = missing ?: parts.joinToLine(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.l)
            .padding(top = KatariTheme.spacing.s),
        role = TextRole.Supporting,
        tone = if (missing != null) ContentTone.Primary else ContentTone.Inherit,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun DownloadChoiceGroup(
    group: EntryDownloadOptionGroup,
    selectedKey: String?,
    selectedCount: Int,
    onSelected: (String?) -> Unit,
) {
    if (group.options.isEmpty() && group.defaultLabel == null) return
    // Picking the automatic option again makes it the group's own pick.
    val shownKey = selectedKey ?: group.automaticKey
    RowGroupHeader(text = group.label)
    RowGroup {
        group.defaultLabel?.let { defaultLabel ->
            row {
                ChoiceRow(title = defaultLabel, selected = shownKey == null, onClick = { onSelected(null) })
            }
        }
        group.options.forEach { option ->
            row(key = option.key) {
                val note = option.sizeBytes
                    ?.let { stringResource(MR.strings.about_amount, shortFileSize(it * selectedCount)) }
                    ?: option.note
                ChoiceRow(
                    title = option.label,
                    selected = shownKey == option.key,
                    onClick = { onSelected(option.key) },
                    trailing = note?.let { { Text(it, role = TextRole.Supporting) } },
                )
            }
        }
    }
}
