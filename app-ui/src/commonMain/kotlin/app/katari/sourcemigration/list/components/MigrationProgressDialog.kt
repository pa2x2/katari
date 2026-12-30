package app.katari.sourcemigration.list.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.ProgressDialog
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MigrationProgressDialog(
    progress: Float,
    exitMigration: () -> Unit,
) {
    ProgressDialog(
        message = stringResource(MR.strings.sourceMigration_migrating),
        progress = { progress },
        cancel = DialogAction(
            label = stringResource(MR.strings.action_cancel),
            onClick = exitMigration,
        ),
    )
}
