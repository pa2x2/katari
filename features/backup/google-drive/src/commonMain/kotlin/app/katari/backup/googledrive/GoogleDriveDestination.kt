package app.katari.backup.googledrive

import app.katari.backup.googledrive.account.DriveProperties
import app.katari.backup.googledrive.account.GoogleDriveAccount
import app.katari.backup.googledrive.account.GoogleDriveState
import app.katari.backup.googledrive.api.DriveFailure
import app.katari.backup.googledrive.api.DriveFile
import app.katari.backup.googledrive.api.GoogleDriveApi
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AddToDrive
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.create.BackupFileNames
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationUnreachable
import eu.kanade.tachiyomi.data.backup.destination.BackupReadiness
import eu.kanade.tachiyomi.data.backup.destination.FetchedBackups
import eu.kanade.tachiyomi.data.backup.destination.OutgoingBackup
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_sign_in
import tachiyomi.i18n.backup_destination_google_drive
import tachiyomi.i18n.backup_destination_not_set_up
import tachiyomi.i18n.google_drive_access_removed
import tachiyomi.i18n.google_drive_backups_note
import tachiyomi.i18n.text.joinToLine
import java.io.IOException
import java.time.Instant

/**
 * A folder the person names in their Google Drive, with a folder for each device inside (D011, D013). Katari sees
 * only the files it made there, so Restore lists the backups any of the person's devices made, and none they put in
 * the folder by hand.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class GoogleDriveDestination(
    private val account: GoogleDriveAccount,
    private val fileNames: BackupFileNames,
    private val fetched: FetchedBackups,
) : BackupDestination {
    override val id: String = ID
    override val name = MR.strings.backup_destination_google_drive
    override val icon = MaterialSymbols.Rounded.AddToDrive
    override val backupsNote = MR.strings.google_drive_backups_note
    override val needsNetwork: Boolean = true

    override fun place(): Flow<BackupDestinationPlace> = account.state.map { state ->
        when (state) {
            GoogleDriveState.SignedOut -> BackupDestinationPlace.NeedsSetup(MR.strings.backup_destination_not_set_up)
            is GoogleDriveState.AccessRemoved -> BackupDestinationPlace.NeedsSetup(
                MR.strings.google_drive_access_removed,
                isProblem = true,
                action = MR.strings.action_sign_in,
            )
            is GoogleDriveState.SignedIn -> BackupDestinationPlace.Ready(
                listOf(state.folderName, state.deviceFolderName).joinToLine(" › "),
                link = state.deviceFolderId.takeIf { it.isNotEmpty() }?.let { "$FOLDER_PAGE$it" },
            )
        }
    }

    override suspend fun readiness(): BackupReadiness = when (account.state.first()) {
        is GoogleDriveState.SignedIn -> BackupReadiness.Ready
        is GoogleDriveState.AccessRemoved -> BackupReadiness.Waiting(MR.strings.google_drive_access_removed)
        GoogleDriveState.SignedOut -> BackupReadiness.Waiting(MR.strings.backup_destination_not_set_up)
    }

    override suspend fun save(backup: OutgoingBackup, keep: Int) = withDrive { api, deviceFolder ->
        val installation = account.installationId()
        val details = backup.details
        val properties = mapOf(
            DriveProperties.KIND to DriveProperties.KIND_BACKUP,
            DriveProperties.DEVICE to installation,
            DriveProperties.MADE_AT to details.createdAt.toString(),
            DriveProperties.PROFILES to details.profiles.toString(),
            DriveProperties.MANUAL to details.isManual.toString(),
        )
        val _ = api.upload(backup.file, fileNames.newFileName(), deviceFolder, properties)
        // Only once the new one is in, so a failed backup never costs an old one. By Drive's time: backups made while
        // this device's clock was ahead would push out every one after them
        api.list(backupsQuery(installation))
            .sortedByDescending { it.createdTime }
            .drop(keep.coerceAtLeast(1))
            .forEach { api.delete(it.id) }
    }

    override suspend fun backups(): List<StoredBackup> = withDrive { api, _ ->
        val installation = account.installationId()
        val deviceNames = account.deviceFolderNames(api)
        api.list(backupsQuery(device = null))
            .map { file -> file.stored(installation, deviceNames) }
            .sortedByDescending { it.madeAt }
    }

    override suspend fun fetch(backup: StoredBackup): DocumentUri = fetched.fetch(this, backup) { target ->
        withDrive { api, _ -> api.download(backup.id, target) }
    }

    override suspend fun delete(backup: StoredBackup) {
        withDrive { api, _ -> api.delete(backup.id) }
    }

    /**
     * Makes [call] through the account. Drive that can't be reached, or asks to slow down, is
     * [BackupDestinationUnreachable], so the backup waits for a later try; a sign-in Google stopped taking fails with
     * [app.katari.backup.googledrive.account.GoogleDriveSignedOut], whose message says so.
     */
    private suspend fun <T> withDrive(call: suspend (GoogleDriveApi, String) -> T): T = try {
        account.withDrive(call)
    } catch (e: IOException) {
        throw BackupDestinationUnreachable(e.message, e)
    } catch (e: DriveFailure.Busy) {
        throw BackupDestinationUnreachable(e.message, e)
    }

    private fun backupsQuery(device: String?): String = listOfNotNull(
        DriveProperties.has(DriveProperties.KIND, DriveProperties.KIND_BACKUP),
        device?.let { DriveProperties.has(DriveProperties.DEVICE, it) },
        "trashed=false",
    ).joinToString(" and ")

    private fun DriveFile.madeAt(): Long = appProperties[DriveProperties.MADE_AT]?.toLongOrNull()
        ?: createdTime?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        ?: 0L

    /** This backup as Restore lists it, its device named by that device's folder in [deviceNames]. */
    private fun DriveFile.stored(installation: String, deviceNames: Map<String, String>): StoredBackup {
        val device = appProperties[DriveProperties.DEVICE]
        return StoredBackup(
            id = id,
            madeAt = madeAt(),
            size = size ?: 0L,
            profiles = appProperties[DriveProperties.PROFILES]?.toIntOrNull(),
            kind = when (appProperties[DriveProperties.MANUAL]) {
                "true" -> StoredBackup.Kind.MANUAL
                "false" -> StoredBackup.Kind.AUTOMATIC
                else -> null
            },
            device = device?.let {
                StoredBackup.Device(
                    name = deviceNames[it].orEmpty(),
                    isThisDevice = it == installation,
                    isRemoved = false,
                )
            },
        )
    }

    companion object {
        const val ID: String = "google-drive"

        // Drive's web page of a folder, by the folder's ID
        private const val FOLDER_PAGE = "https://drive.google.com/drive/folders/"
    }
}
