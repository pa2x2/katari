package app.katari.sync.ui.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.LinkText
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.rememberOpenSyncGuide
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before this device leaves its account (D030). While changes made here wait to be sent, it says how many and
 * that the other devices won't get them, and offers Sync now to send them first, or, while they wait for syncing to
 * resume or for Wi-Fi, says what sends them. The count follows the status, so the warning goes once they are sent;
 * Disconnect still leaves at once.
 */
@Composable
internal fun DisconnectDialog(
    status: SyncStatus?,
    onSyncNow: () -> Unit,
    onDisconnect: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val link = status?.link as? SyncStatus.Link.Linked
    val notSyncing = status?.link as? SyncStatus.Link.NotSyncing
    val server = (link?.server ?: notSyncing?.server)?.host.orEmpty()
    val unsent = status?.unsent?.toInt() ?: 0
    val held = when (status?.unsentBecause) {
        SyncStatus.UnsentReason.PAUSED -> MR.strings.sync_disconnect_unsent_paused
        SyncStatus.UnsentReason.WAITING_FOR_WIFI -> platformPresentation.network.syncDisconnectWaitingNote
        else -> null
    }
    // Sync now does nothing while syncing is stopped, such as until this device signs in again, or held back
    val canSend = unsent > 0 && link?.stopped == null && held == null
    val openGuide = rememberOpenSyncGuide()
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_disconnect_title),
        confirm = DialogAction(stringResource(MR.strings.sync_action_disconnect), onDisconnect, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(
            label = stringResource(MR.strings.sync_action_sync_now),
            onClick = onSyncNow,
            enabled = status?.canSyncNow == true,
        ).takeIf { canSend },
        learnMore = { openGuide("${SyncGuide.SYNC}#remove") },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            if (unsent > 0) {
                val warning = pluralStringResource(MR.plurals.sync_unsent_warning, unsent, unsent, server)
                Text(
                    held?.let { "$warning ${stringResource(it)}" } ?: warning,
                    tone = ContentTone.Warning,
                )
            }
            Text(
                stringResource(
                    if (notSyncing !=
                        null
                    ) {
                        MR.strings.sync_disconnect_not_syncing_text
                    } else {
                        MR.strings.sync_disconnect_text
                    },
                    server,
                ),
            )
            link?.let {
                LinkText(stringResource(MR.strings.sync_action_open_account_page), rememberOpenAccountPage(it.server))
            }
        }
    }
}
