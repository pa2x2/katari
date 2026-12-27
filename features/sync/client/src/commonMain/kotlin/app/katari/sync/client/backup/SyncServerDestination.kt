package app.katari.sync.client.backup

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cloud
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.PendingChanges
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.server.Refusal
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.client.server.accountPage
import app.katari.sync.client.server.shownAddress
import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.protocol.device.DeviceId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationUnreachable
import eu.kanade.tachiyomi.data.backup.destination.BackupReadiness
import eu.kanade.tachiyomi.data.backup.destination.FetchedBackups
import eu.kanade.tachiyomi.data.backup.destination.OutgoingBackup
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.MR
import tachiyomi.i18n.backup_destination_not_set_up
import tachiyomi.i18n.backup_destination_sync_server
import tachiyomi.i18n.backup_waiting_for_sync
import java.io.FileNotFoundException
import java.io.IOException

/**
 * The account's sync server, which keeps each device's backups in a set of its own (D005) and the ones the person
 * uploaded on its web page. A device may keep its backups there without syncing (D017). While this device syncs, a
 * backup waits until the device has every change the server has
 * and the server has every change made here (D002), so it never holds an older state than the account's.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class SyncServerDestination(
    private val connection: SyncConnection,
    private val clients: SyncServerClients,
    private val runs: SyncRuns,
    private val pending: PendingChanges,
    private val preferences: SyncPreferences,
    private val fetched: FetchedBackups,
) : BackupDestination {
    override val id: String = ID
    override val name = MR.strings.backup_destination_sync_server
    override val icon = MaterialSymbols.Rounded.Cloud
    override val needsNetwork: Boolean = true

    override fun place(): Flow<BackupDestinationPlace> = connection.states().map { state ->
        val server = state.server
        if (state.isLinked && server != null) {
            BackupDestinationPlace.Ready(server.shownAddress, link = server.accountPage.toString())
        } else {
            BackupDestinationPlace.NeedsSetup(MR.strings.backup_destination_not_set_up)
        }
    }

    override suspend fun readiness(): BackupReadiness {
        val state = connection.state()
        if (!state.isLinked) return BackupReadiness.Waiting(MR.strings.backup_destination_not_set_up)
        // A device that doesn't sync, or doesn't now, has nothing to catch up with
        if (!state.syncs || preferences.paused.get()) return BackupReadiness.Ready
        val caughtUp = runs.runAndWait() == SyncOutcome.SYNCED && pending.count() == 0L
        return if (caughtUp) BackupReadiness.Ready else BackupReadiness.Waiting(MR.strings.backup_waiting_for_sync)
    }

    override suspend fun save(backup: OutgoingBackup, keep: Int) {
        val kind = if (backup.details.isManual) BackupKind.MANUAL else BackupKind.AUTOMATIC
        try {
            val _ = withServer { client, _ ->
                client.uploadBackup(backup.file, kind, backup.details.createdAt, backup.details.profiles, keep)
                    ?: throw IllegalStateException("The backup is larger than the sync server takes")
            }
        } catch (e: SyncFailure.Refused) {
            if (e.reason != Refusal.StorageFull) throw e
            throw IllegalStateException("The backup doesn't fit in the account's storage on the sync server", e)
        }
    }

    override suspend fun backups(): List<StoredBackup> = withServer { client, device ->
        client.backups().backups.sortedByDescending { it.madeAtMillis }.map { it.stored(thisDevice = device) }
    }

    override suspend fun fetch(backup: StoredBackup): DocumentUri = fetched.fetch(this, backup) { target ->
        val found = withServer { client, _ -> client.downloadBackup(backup.id.toLong(), target) }
        if (!found) throw FileNotFoundException("The sync server no longer has this backup")
    }

    override suspend fun delete(backup: StoredBackup) {
        val _ = withServer { client, _ -> client.deleteBackup(backup.id.toLong()) }
    }

    /**
     * Makes [call] to the account's server as this device. A server that can't be reached, or refuses for something
     * that passes by itself, is [BackupDestinationUnreachable]; any other refusal is left for a sync run to act on, such
     * as this device having been removed.
     */
    private suspend fun <T> withServer(call: suspend (SyncServerClient, DeviceId) -> T): T {
        val state = connection.state()
        val server = state.server
        val device = state.device
        check(state.isLinked && server != null && device != null) { "This device isn't signed in to a sync server" }
        val token = try {
            connection.token()
        } catch (e: IOException) {
            throw BackupDestinationUnreachable("Can't read the sync device token now", e)
        } ?: throw IllegalStateException("This device has to sign in to its sync server again")
        return try {
            call(clients.of(server, token), device)
        } catch (e: SyncFailure.Refused) {
            if (e.reason.passes) throw BackupDestinationUnreachable(e.message, e)
            runs.request()
            throw e
        } catch (e: SyncFailure) {
            throw BackupDestinationUnreachable(e.message, e)
        }
    }

    private fun AccountBackup.stored(thisDevice: DeviceId) = StoredBackup(
        id = id.toString(),
        madeAt = madeAtMillis,
        size = size,
        profiles = profiles.takeIf { kind != BackupKind.UPLOADED },
        kind = when (kind) {
            BackupKind.AUTOMATIC -> StoredBackup.Kind.AUTOMATIC
            BackupKind.MANUAL -> StoredBackup.Kind.MANUAL
            BackupKind.UPLOADED -> StoredBackup.Kind.UPLOADED
        },
        device = device?.let {
            StoredBackup.Device(deviceName, isThisDevice = it == thisDevice, isRemoved = deviceRemoved)
        },
    )

    companion object {
        const val ID: String = "sync-server"
    }
}
