package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.rememberOpenSyncGuide
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How far a restore reaches on a device that syncs (D046a): this device, the default, where restored values count as
 * made when the backup was made, or the whole account, which every device returns to.
 */
@Composable
internal fun RestoreReachSection(createdAt: Long, rollBack: Boolean, onRollBackChange: (Boolean) -> Unit) {
    val made = rememberBackupTimeText(createdAt)
    BackupSection(
        title = stringResource(MR.strings.sync_restore_reach),
        rows = listOf(
            {
                ChoiceRow(
                    title = stringResource(MR.strings.sync_restore_here),
                    subtitle = stringResource(MR.strings.sync_restore_here_text, made),
                    selected = !rollBack,
                    onClick = { onRollBackChange(false) },
                )
            },
            {
                ChoiceRow(
                    title = stringResource(MR.strings.sync_restore_rollback),
                    subtitle = stringResource(MR.strings.sync_restore_rollback_text, made),
                    selected = rollBack,
                    onClick = { onRollBackChange(true) },
                )
            },
        ),
    )
}

/**
 * The second ask before an account rollback, saying what every device loses, and what stays there for not syncing here
 * ([keptHere]).
 */
@Composable
internal fun RollBackConfirmDialog(
    createdAt: Long,
    keptHere: List<String>,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val openGuide = rememberOpenSyncGuide()
    ConfirmDialog(
        title = stringResource(MR.strings.sync_rollback_confirm_title),
        text = listOfNotNull(
            stringResource(MR.strings.sync_rollback_confirm_text, rememberBackupTimeText(createdAt)),
            keptHere.takeIf { it.isNotEmpty() }
                ?.let { stringResource(MR.strings.sync_rollback_confirm_kept, it.joinToNames()) },
        ).joinToString("\n\n"),
        confirmLabel = stringResource(MR.strings.sync_action_roll_back),
        onConfirm = onConfirm,
        onDismissRequest = onDismissRequest,
        destructive = true,
        learnMore = { openGuide("${SyncGuide.SYNC}#restore") },
    )
}
