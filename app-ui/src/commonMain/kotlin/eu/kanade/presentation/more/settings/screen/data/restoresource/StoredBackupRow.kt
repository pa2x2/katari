package eu.kanade.presentation.more.settings.screen.data.restoresource

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import eu.kanade.presentation.more.settings.screen.data.rememberBackupTimeText
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** One backup a destination holds, such as "30 Nov 2026, 09:12 · Automatic · 38.2 MB · 3 profiles". */
@Composable
fun StoredBackupRow(
    backup: StoredBackup,
    isFetching: Boolean,
    onRestore: () -> Unit,
    onSaveCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val details = if (isFetching) {
        stringResource(MR.strings.restore_downloading)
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
        ).joinToString(" · ")
    }
    SettingsRow(
        title = rememberBackupTimeText(backup.madeAt),
        subtitle = details,
        enabled = !isFetching,
        trailing = {
            OverflowMenu { close ->
                DropdownMenuItem(
                    label = stringResource(MR.strings.restore_save_copy),
                    onClick = {
                        close()
                        onSaveCopy()
                    },
                )
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_delete),
                    onClick = {
                        close()
                        onDelete()
                    },
                )
            }
        },
        onClick = onRestore,
    )
}
