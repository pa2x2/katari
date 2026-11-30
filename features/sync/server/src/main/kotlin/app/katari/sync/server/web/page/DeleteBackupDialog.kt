package app.katari.sync.server.web.page

import app.katari.sync.protocol.backup.AccountBackup
import kotlinx.html.FlowContent

/** Asks before deleting [backup], naming whose it is, when it was made and its size, since nothing brings it back. */
internal fun FlowContent.deleteBackupDialog(backup: AccountBackup, formToken: String) {
    confirmDialog(
        id = "delete-backup-${backup.id}",
        opener = DialogOpener("Delete", ButtonStyle.DangerText),
        heading = "Delete this backup?",
        action = ownBackupDeletionPath(backup.id),
        formToken = formToken,
        confirm = "Delete backup",
        confirmStyle = ButtonStyle.DangerFilled,
        pagePath = ACCOUNT_PATH,
    ) {
        // An uploaded backup's set already says how it got here
        +(if (backup.device == null) backup.setName else "${backup.setName} · ${backup.kindText}")
        +" · "
        backupTime(backup.madeAtMillis)
        +" · ${byteSizeText(backup.size)}. A deleted backup can't be restored."
    }
}
