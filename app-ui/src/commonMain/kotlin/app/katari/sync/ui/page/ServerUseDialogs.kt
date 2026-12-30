package app.katari.sync.ui.page

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.rememberOpenSyncGuide
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Asks before this device stops syncing to only keep backups (D017): syncing again starts with a first sync. */
@Composable
internal fun StopSyncingDialog(onStop: () -> Unit, onDismissRequest: () -> Unit) {
    val openGuide = rememberOpenSyncGuide()
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_stop_title),
        confirm = DialogAction(stringResource(MR.strings.sync_action_stop_syncing), onStop, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        learnMore = { openGuide("${SyncGuide.SYNC}#server-use") },
    ) {
        Text(stringResource(MR.strings.sync_stop_text))
    }
}

/** Offers to disconnect once this device neither syncs nor keeps backups on [server]. */
@Composable
internal fun NothingUsesServerDialog(server: String, onDisconnect: () -> Unit, onDismissRequest: () -> Unit) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_disconnect_title),
        confirm = DialogAction(stringResource(MR.strings.sync_action_disconnect), onDisconnect, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.sync_action_stay_signed_in), onDismissRequest),
    ) {
        Text(stringResource(MR.strings.sync_disconnect_not_syncing_text, server))
    }
}
