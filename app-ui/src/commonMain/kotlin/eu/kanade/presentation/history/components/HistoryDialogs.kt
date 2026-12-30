package eu.kanade.presentation.history.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.DeleteSweep
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun HistoryRemoveDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onRemove: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(MR.strings.history_remove_title),
        text = stringResource(MR.strings.history_remove_text, title),
        confirmLabel = stringResource(MR.strings.action_remove),
        onConfirm = {
            onRemove()
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
        destructive = true,
        icon = MaterialSymbols.Rounded.Delete,
    )
}

@Composable
fun HistoryClearDialog(
    historySyncs: Boolean,
    statisticsSync: Boolean,
    onDismissRequest: () -> Unit,
    onClear: (clearStatistics: Boolean) -> Unit,
) {
    var clearStatistics by rememberSaveable { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.clear_history_title),
        icon = MaterialSymbols.Rounded.DeleteSweep,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_clear),
            onClick = {
                onClear(clearStatistics)
                onDismissRequest()
            },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
            Text(text = stringResource(MR.strings.clear_history_text))
            CheckRow(
                title = stringResource(MR.strings.clear_history_statistics),
                subtitle = stringResource(MR.strings.clear_history_statistics_summary),
                checked = clearStatistics,
                onCheckedChange = { clearStatistics = it },
            )
            if (historySyncs || (clearStatistics && statisticsSync)) {
                Text(text = stringResource(MR.strings.happens_on_linked_devices))
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun HistoryClearDialogPreview() {
    KatariPreviewTheme {
        HistoryClearDialog(
            historySyncs = true,
            statisticsSync = true,
            onDismissRequest = {},
            onClear = {},
        )
    }
}
