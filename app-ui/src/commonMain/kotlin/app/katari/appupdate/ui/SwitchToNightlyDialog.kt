package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Asks before nightlies are offered, since one that changed the library can't be swapped for the last stable version. */
@Composable
internal fun SwitchToNightlyDialog(
    onDismissRequest: () -> Unit,
    onBackUp: () -> Unit,
    onSwitch: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.switch_to_nightly_title),
        confirm = DialogAction(stringResource(MR.strings.action_switch), onSwitch),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(stringResource(MR.strings.action_back_up_first), onBackUp),
    ) {
        Text(stringResource(MR.strings.switch_to_nightly_description))
    }
}
