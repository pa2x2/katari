package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.data.rememberStorageLocationPicker
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.*

/** The storage location's automatic backup folder, which moves with the storage location the person picks. */
@Inject
@ContributesIntoSet(AppScope::class)
class StorageLocationPage(private val storageManager: StorageManager) : BackupDestinationPage {
    override val destinationId: String = BackupPreferences.STORAGE_LOCATION
    override val note = null
    override val backupsNote = null
    override val setUpToRestoreHint = MR.strings.restore_storage_location_hint

    @Composable
    override fun placeItems(place: BackupDestinationPlace?) = listOf(
        placeItem(
            MR.strings.backup_place_folder,
            place,
            MR.strings.backup_open_folder,
            opensPage = false,
            onClick = rememberOpenPlace().takeIf { storageManager.canPickLocation },
        ),
    )

    @Composable
    override fun rememberOpenPlace(): () -> Unit = rememberStorageLocationPicker()
}
