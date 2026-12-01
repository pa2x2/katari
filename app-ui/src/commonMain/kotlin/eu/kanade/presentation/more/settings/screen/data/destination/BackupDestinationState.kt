package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace

/**
 * A destination as the backup settings show it. [place] is null until the destination says where it is. Times are
 * epoch milliseconds, 0 for never; [lastFailure] is empty while the last automatic backup got there. [isBackingUp]
 * while a backup is under way for it.
 */
@Immutable
data class BackupDestinationState(
    val destination: BackupDestination,
    val place: BackupDestinationPlace? = null,
    val isAutomatic: Boolean = false,
    val keep: Int = 0,
    val lastBackupAt: Long = 0,
    val kept: Int = 0,
    val lastFailure: String = "",
    val waitingSince: Long = 0,
    val isBackingUp: Boolean = false,
) {
    val isSetUp: Boolean get() = place is BackupDestinationPlace.Ready
}
