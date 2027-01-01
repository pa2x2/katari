package eu.kanade.tachiyomi.data.backup.destination

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Folder
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.create.BackupFileNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.domain.storage.service.StorageLocationState
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.*
import java.io.FileNotFoundException

/**
 * The automatic backup folder in the storage location. It holds this install's backups only: [BackupFileNames] tells
 * them from the ones other installs sharing the folder write, and from backups the person put there.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class StorageLocationDestination(
    private val storageManager: StorageManager,
    private val files: StorageFileResolver,
    private val fileNames: BackupFileNames,
) : BackupDestination {
    override val id: String = BackupPreferences.STORAGE_LOCATION
    override val name = MR.strings.pref_storage_location
    override val icon = MaterialSymbols.Rounded.Folder
    override val needsNetwork: Boolean = false

    override fun place(): Flow<BackupDestinationPlace> = storageManager.locationStates()
        .map(::placeIn)
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    private fun placeIn(state: StorageLocationState): BackupDestinationPlace {
        val folder = if (state == StorageLocationState.Ready) storageManager.getAutomaticBackupsDirectory() else null
        return if (folder != null) {
            // A device without a folder picker has no file manager to open the folder in either
            BackupDestinationPlace.Ready(
                folder.displayablePath,
                link = folder.uri.takeIf { storageManager.canPickLocation },
            )
        } else {
            BackupDestinationPlace.NeedsSetup(
                reason = problemOf(state),
                isProblem = state != StorageLocationState.NotPicked,
                action = MR.strings.action_choose_folder,
            )
        }
    }

    /** Why no backup can go there. A location that is ready yet has no backup folder doesn't let one be made. */
    private fun problemOf(state: StorageLocationState): StringResource = when (state) {
        StorageLocationState.NotPicked -> MR.strings.no_location_set
        StorageLocationState.Gone -> MR.strings.backup_folder_gone
        StorageLocationState.ReadOnly, StorageLocationState.Ready -> MR.strings.backup_folder_read_only
    }

    // A folder on the device always holds the device's state as it is, once there is one: until a storage location is
    // picked, which a new install's first automatic backup can run before, a backup would only be made to fail.
    override suspend fun readiness(): BackupReadiness = withContext(Dispatchers.IO) {
        when (val place = placeIn(storageManager.locationState())) {
            is BackupDestinationPlace.Ready -> BackupReadiness.Ready
            is BackupDestinationPlace.NeedsSetup -> BackupReadiness.Waiting(place.reason)
        }
    }

    override suspend fun save(backup: OutgoingBackup, keep: Int) = withContext(Dispatchers.IO) {
        val folder = folder()
        val file = folder.createFile(fileNames.newFileName())
            ?: throw IllegalStateException("Couldn't create a backup file in ${folder.displayablePath}")
        try {
            file.openOutputStream().use { output -> backup.file.inputStream().use { it.copyTo(output) } }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        // Only once the new one is complete, so a failed backup never costs an old one. Those made while the clock was
        // ahead go first, as they would push out every one after them
        val now = System.currentTimeMillis()
        val (ahead, before) = ownBackups(folder).filter { it.name != file.name }.partition { it.lastModified > now }
        (before + ahead).drop(keep.coerceAtLeast(1) - 1).forEach { it.file.delete() }
    }

    override suspend fun backups(): List<StoredBackup> = withContext(Dispatchers.IO) {
        val folder = storageManager.getAutomaticBackupsDirectory() ?: return@withContext emptyList()
        ownBackups(folder).map { listed ->
            StoredBackup(id = listed.file.uri, madeAt = listed.lastModified.coerceAtLeast(0), size = listed.length)
        }
    }

    override suspend fun fetch(backup: StoredBackup): DocumentUri = DocumentUri(backup.id)

    override suspend fun delete(backup: StoredBackup) {
        withContext(Dispatchers.IO) { files.fromUri(backup.id)?.delete() }
    }

    private fun folder(): StorageFile =
        storageManager.getAutomaticBackupsDirectory() ?: throw FileNotFoundException("No storage location is set")

    // Their names hold the date, so they sort newest first by name
    private fun ownBackups(folder: StorageFile) = folder.listWithDetails()
        .filter { !it.isDirectory && it.name?.let(fileNames::isOwnBackup) == true }
        .sortedByDescending { it.name }
}
