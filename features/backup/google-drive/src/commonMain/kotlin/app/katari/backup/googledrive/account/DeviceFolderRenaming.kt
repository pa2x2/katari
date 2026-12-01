package app.katari.backup.googledrive.account

import app.katari.core.metro.LaunchTask
import app.katari.domain.device.DeviceName
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Renames this device's folder in Google Drive when the device is renamed, so the other devices' Restore lists its
 * backups by the new name without waiting for its next backup. A rename sync made while the app was closed is
 * followed at launch.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class DeviceFolderRenaming(private val account: GoogleDriveAccount, private val deviceName: DeviceName) : LaunchTask {
    override suspend fun run(scope: CoroutineScope) {
        scope.launch { deviceName.changes().collectLatest { account.followDeviceName() } }
    }
}
