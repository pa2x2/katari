package app.katari.sync.ui.localsource

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.localsource.LocalTitleLoss
import app.katari.sync.records.localtitle.HeldFiles
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before the title named [title] is deleted from the server, listing what goes from where, and whether the files
 * people put on their devices go too.
 */
@Composable
internal fun DeleteFromServerDialog(
    title: String,
    loss: LocalTitleLoss,
    onDelete: (ownFilesToo: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var alsoOwnFiles by rememberSaveable { mutableStateOf(false) }
    val (losing, keeping) = loss.devices.partition { it.takesTitles }
    val hasOwnFiles = losing.any { it.held.own.count > 0 }
    val leavesNothing = keeping.all { it.held.files.count == 0 }
    val deletesOwnFiles = hasOwnFiles && alsoOwnFiles
    val rows = lossRows(loss, deletesOwnFiles)
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_local_title_delete_title, title),
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(
                if (deletesOwnFiles) MR.strings.sync_local_title_delete_everywhere else MR.strings.action_delete,
            ),
            onClick = { onDelete(deletesOwnFiles) },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        val state = rememberLazyListState()
        DialogScrollEdges(state) {
            RowList(state = state) {
                rowGroupItems(rows) { LossRow(it) }
                item { RowGroupGap() }
                item {
                    if (hasOwnFiles) {
                        CheckRow(
                            title = stringResource(MR.strings.sync_local_title_delete_own),
                            subtitle = when {
                                !leavesNothing -> null
                                alsoOwnFiles -> stringResource(MR.strings.sync_local_title_delete_nothing_left)
                                else -> stringResource(MR.strings.sync_local_title_delete_own_off)
                            },
                            checked = alsoOwnFiles,
                            onCheckedChange = { alsoOwnFiles = it },
                        )
                    } else if (leavesNothing) {
                        Text(stringResource(MR.strings.sync_local_title_delete_nothing_left))
                    }
                }
            }
        }
    }
}

/** [what] is on [place], and [outcome] says what becomes of it. */
private class Loss(val place: String, val what: String, val outcome: StringResource, val stays: Boolean = false)

@Composable
private fun LossRow(loss: Loss) {
    SettingsRow(
        title = loss.place,
        subtitle = loss.what,
        trailing = {
            Text(
                text = stringResource(loss.outcome),
                role = TextRole.Label,
                tone = if (loss.stays) ContentTone.Success else ContentTone.Error,
            )
        },
    )
}

@Composable
private fun lossRows(loss: LocalTitleLoss, deletesOwnFiles: Boolean): List<Loss> = buildList {
    val deleted = MR.strings.sync_local_title_files_deleted
    if (loss.onServer.count > 0) {
        add(Loss(stringResource(MR.strings.place_on_server), filesText(MR.plurals.files_count, loss.onServer), deleted))
    }
    loss.devices.forEach { (device, held, takesTitles) ->
        val name = device?.description?.name ?: stringResource(MR.strings.this_device)
        if (!takesTitles) {
            if (held.files.count > 0) {
                val files = filesText(MR.plurals.files_count, held.files)
                add(Loss(name, files, MR.strings.sync_local_title_files_stay_there, stays = true))
            }
            return@forEach
        }
        if (held.own.count > 0) {
            val outcome = when {
                deletesOwnFiles -> deleted
                device == null -> MR.strings.sync_local_title_files_stay_here
                else -> MR.strings.sync_local_title_files_stay_there
            }
            val files = filesText(MR.plurals.sync_local_title_added_files, held.own)
            add(Loss(name, files, outcome, stays = !deletesOwnFiles))
        }
        if (held.downloaded.count > 0) {
            add(Loss(name, filesText(MR.plurals.sync_local_title_downloaded_files, held.downloaded), deleted))
        }
        if (held.own.count == 0 && held.downloaded.count == 0) {
            add(Loss(name, stringResource(MR.strings.in_library), MR.strings.sync_local_title_taken_out))
        }
    }
}

@Composable
private fun filesText(text: PluralsResource, files: HeldFiles): String = stringResource(
    MR.strings.list_pair,
    pluralStringResource(text, files.count, files.count),
    shortFileSize(files.bytes),
)
