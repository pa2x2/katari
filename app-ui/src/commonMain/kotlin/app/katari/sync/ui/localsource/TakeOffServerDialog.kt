package app.katari.sync.ui.localsource

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before the title named [title] is taken off the server, where the other devices would miss it, and with it the
 * [filesNotHere] that this device doesn't have either.
 */
@Composable
internal fun TakeOffServerDialog(
    title: String,
    filesNotHere: Int,
    onTakeOff: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_local_title_take_off_title, title),
        confirm = DialogAction(stringResource(MR.strings.sync_local_title_take_off), onTakeOff, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            Text(stringResource(MR.strings.sync_local_title_take_off_text))
            FilesNotHereWarning(filesNotHere)
        }
    }
}

/** Says that [files] files are lost as what they are of leaves the server, since they aren't on this device. */
@Composable
internal fun FilesNotHereWarning(files: Int) {
    if (files > 0) {
        Text(
            text = pluralStringResource(MR.plurals.sync_local_title_take_off_not_here, files, files),
            tone = ContentTone.Error,
        )
    }
}
