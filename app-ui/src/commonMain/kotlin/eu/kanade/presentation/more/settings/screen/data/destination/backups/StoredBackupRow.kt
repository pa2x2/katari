package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import eu.kanade.presentation.more.settings.screen.data.rememberBackupTimeText
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** One backup a destination holds, such as "30 Nov 2026, 09:12 · Automatic · 38.2 MB · 3 profiles". */
@Composable
fun StoredBackupRow(
    backup: StoredBackup,
    isFetching: Boolean,
    onRestore: () -> Unit,
    onSaveCopy: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val details = if (isFetching) {
        stringResource(MR.strings.download_state_downloading)
    } else {
        listOfNotNull(
            when (backup.kind) {
                StoredBackup.Kind.AUTOMATIC -> stringResource(MR.strings.backup_kind_automatic)
                StoredBackup.Kind.MANUAL -> stringResource(MR.strings.backup_kind_manual)
                StoredBackup.Kind.UPLOADED -> stringResource(MR.strings.restore_set_uploaded)
                null -> null
            },
            fileSize(backup.size),
            backup.profiles?.takeIf { it > 0 }?.let { pluralStringResource(MR.plurals.backup_profile_count, it, it) },
        ).joinToLine()
    }
    // A right-click on the row opens what its ⋮ menu holds
    ContextMenuBox(menu = { close -> StoredBackupMenuItems(close, onSaveCopy, onDelete) }, enabled = !isFetching) {
        SettingsRow(
            title = rememberBackupTimeText(backup.madeAt),
            subtitle = details,
            enabled = !isFetching,
            trailing = { OverflowMenu { close -> StoredBackupMenuItems(close, onSaveCopy, onDelete) } },
            onClick = onRestore,
        )
    }
}

@Composable
private fun StoredBackupMenuItems(close: () -> Unit, onSaveCopy: (() -> Unit)?, onDelete: () -> Unit) {
    if (onSaveCopy != null) {
        DropdownMenuItem(
            label = stringResource(MR.strings.restore_save_copy),
            onClick = {
                close()
                onSaveCopy()
            },
        )
    }
    DropdownMenuItem(
        label = stringResource(MR.strings.action_delete),
        onClick = {
            close()
            onDelete()
        },
    )
}
