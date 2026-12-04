package app.katari.backupconversion

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import eu.kanade.tachiyomi.data.backup.conversion.BackupApp
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Every app the tool reads, forks as their own choices, to say which wrote the file (D015). */
@Composable
internal fun BackupAppDialog(
    apps: List<BackupApp>,
    selected: BackupApp?,
    detected: BackupApp?,
    onPick: (BackupApp) -> Unit,
    onDismissRequest: () -> Unit,
) {
    ChoiceDialog(
        title = stringResource(MR.strings.backup_conversion_which_app),
        options = apps,
        optionLabel = { it.name },
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) { app ->
        ChoiceRow(
            title = app.name,
            subtitle = stringResource(MR.strings.backup_conversion_detected).takeIf { app == detected },
            selected = app == selected,
            onClick = { onPick(app) },
        )
    }
}
