package app.katari.backup.googledrive.page

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.field.TextField
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Names the Katari folder; Drive renames it too, so the backups stay in it (D013). */
@Composable
internal fun RenameFolderDialog(name: String, onRename: (String) -> Unit, onDismissRequest: () -> Unit) {
    var value by rememberSaveable { mutableStateOf(name) }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.google_drive_rename_title),
        confirm = DialogAction(
            stringResource(MR.strings.action_rename),
            onClick = { onRename(value) },
            enabled = value.isNotBlank() && value.trim() != name,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        TextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(MR.strings.google_drive_folder_name),
            supportingText = stringResource(MR.strings.google_drive_rename_text),
        )
    }
}
