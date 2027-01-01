package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A destination's backups of one device, or the ones uploaded rather than made by a device. [device] and [isUploaded]
 * are both unset for a destination that only holds this device's.
 */
class StoredBackupSet(val device: StoredBackup.Device?, val isUploaded: Boolean, val backups: List<StoredBackup>) {
    val key: String = "${device?.name}:${device?.isThisDevice}:${device?.isRemoved}:$isUploaded"

    /** Whose they are and the room they take together, such as "Pixel 6a · this device · 1.2 MB". */
    @Composable
    fun title(): String = listOf(
        when {
            isUploaded -> stringResource(MR.strings.restore_set_uploaded)
            device == null -> stringResource(MR.strings.this_device)
            device.isThisDevice -> stringResource(MR.strings.restore_set_this_device, device.name)
            device.isRemoved -> stringResource(MR.strings.restore_set_removed_device, device.name)
            else -> device.name
        },
        fileSize(backups.sumOf { it.size }),
    ).joinToLine()
}

/** [backups] in their sets: this device's first, then the other devices', the removed ones' and the uploaded ones. */
fun storedBackupSets(backups: List<StoredBackup>): List<StoredBackupSet> = backups
    .groupBy { it.device to (it.kind == StoredBackup.Kind.UPLOADED) }
    .map { (key, backups) -> StoredBackupSet(key.first, key.second, backups.sortedByDescending { it.madeAt }) }
    .sortedWith(
        compareBy<StoredBackupSet>(
            { it.isUploaded },
            { it.device?.isThisDevice != true },
            { it.device?.isRemoved == true },
            { it.device?.name },
        ),
    )
