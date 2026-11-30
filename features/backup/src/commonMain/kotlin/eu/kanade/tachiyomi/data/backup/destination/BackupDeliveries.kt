package eu.kanade.tachiyomi.data.backup.destination

import app.katari.profiles.core.ProfileDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.BackupCreationProgress
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.domain.work.WorkOutcome
import java.io.File
import kotlin.time.Clock

/**
 * Gets backups to their destinations, the same on every platform; the platforms' background work only runs these
 * passes and shows their notifications.
 *
 * An automatic backup is made once for every picked destination that is ready for it and copied into each one's
 * [BackupOutbox]. Each destination then gets its own delivery, which retries on its own, so a server that can't be
 * reached never holds up the storage location. A picked destination that isn't ready yet is owed a backup, which its
 * delivery makes once it is.
 */
@Inject
@SingleIn(AppScope::class)
class BackupDeliveries(
    private val destinations: BackupDestinations,
    private val preferences: BackupPreferences,
    private val outbox: BackupOutbox,
    private val creatorFactory: BackupCreator.Factory,
    private val profileDatabase: ProfileDatabase,
    // The schedule runs these passes, so it can only be reached once both exist.
    private val schedule: Lazy<BackupCreateSchedule>,
) {
    /** One automatic backup, made for the destinations the person picked. */
    suspend fun backUpAutomatically(onProgress: (BackupCreationProgress) -> Unit): WorkOutcome {
        val picked = preferences.automaticDestinations.get().mapNotNull { destinations[it] }
        if (picked.isEmpty()) return WorkOutcome.Done
        picked.forEach { outbox.setOwed(it.id, true) }

        val ready = picked.filter { isReady(it) }
        if (ready.isNotEmpty()) {
            val file = outbox.newFile()
            try {
                val details = create(file, automaticOptions(), isManual = false, onProgress)
                outbox.putCopies(ready.map { it.id }, file, details)
                ready.forEach { outbox.setOwed(it.id, false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Creating the automatic backup failed" }
                ready.forEach { failed(it.id, e.message) }
            } finally {
                file.delete()
            }
        }
        picked.forEach { schedule.value.deliver(it.id, it.needsNetwork) }
        return WorkOutcome.Done
    }

    /**
     * A backup the person made. Returns the document it was written to, or null when [target] is a destination, whose
     * delivery tells how it ended.
     */
    suspend fun backUpManually(
        target: BackupTarget,
        options: BackupOptions,
        onProgress: (BackupCreationProgress) -> Unit,
    ): DocumentUri? = when (target) {
        is BackupTarget.Destination -> {
            backUpInto(target.id, options, onProgress)
            null
        }
        is BackupTarget.Document -> creatorFactory.create(onProgress).backup(target.uri, options).uri
    }

    private suspend fun backUpInto(
        destinationId: String,
        options: BackupOptions,
        onProgress: (BackupCreationProgress) -> Unit,
    ) {
        val destination = checkNotNull(destinations[destinationId]) { "No backup destination $destinationId" }
        val file = outbox.newFile()
        try {
            outbox.put(destinationId, file, create(file, options, isManual = true, onProgress))
        } finally {
            file.delete()
        }
        schedule.value.deliver(destinationId, destination.needsNetwork)
    }

    /**
     * Takes the newest backup waiting for [destinationId] there, making the backup it is owed first once it is ready
     * for one.
     */
    suspend fun deliver(destinationId: String, onProgress: (BackupCreationProgress) -> Unit): BackupDelivery {
        val destination = destinations[destinationId] ?: run {
            outbox.clear(destinationId)
            return BackupDelivery.Idle
        }
        val backup = outbox.newest(destinationId) ?: owedBackup(destination, onProgress) ?: return idleOrWaiting(
            destination,
        )
        return try {
            destination.save(backup, preferences.keep(destinationId).get())
            outbox.remove(backup)
            preferences.lastBackupAt(destinationId).set(Clock.System.now().toEpochMilliseconds())
            preferences.kept(destinationId).set(
                destination.backups().count { it.device == null || it.device.isThisDevice },
            )
            preferences.lastFailure(destinationId).delete()
            preferences.waitingSince(destinationId).delete()
            BackupDelivery.Delivered(destination, backup.details)
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupDestinationUnreachable) {
            logcat(LogPriority.WARN, e) { "Backup destination $destinationId can't be reached" }
            BackupDelivery.Unreachable
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Saving the backup in $destinationId failed" }
            outbox.remove(backup)
            if (!backup.details.isManual) failed(destinationId, e.message)
            BackupDelivery.Failed(destination, e.message, backup.details.isManual)
        }
    }

    private suspend fun owedBackup(
        destination: BackupDestination,
        onProgress: (BackupCreationProgress) -> Unit,
    ): OutgoingBackup? {
        if (!outbox.isOwed(destination.id) || !isReady(destination)) return null
        val file = outbox.newFile()
        return try {
            outbox.put(destination.id, file, create(file, automaticOptions(), isManual = false, onProgress))
            outbox.setOwed(destination.id, false)
            outbox.newest(destination.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Creating the backup for ${destination.id} failed" }
            file.delete()
            outbox.setOwed(destination.id, false)
            failed(destination.id, e.message)
            null
        }
    }

    private suspend fun idleOrWaiting(destination: BackupDestination): BackupDelivery {
        if (!outbox.isOwed(destination.id)) return BackupDelivery.Idle
        val waitingSince = preferences.waitingSince(destination.id)
        if (waitingSince.get() == 0L) waitingSince.set(Clock.System.now().toEpochMilliseconds())
        return BackupDelivery.Waiting(destination, waitingSince.get())
    }

    private suspend fun isReady(destination: BackupDestination): Boolean = try {
        destination.readiness() == BackupReadiness.Ready
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Couldn't tell whether ${destination.id} is ready for a backup" }
        false
    }

    private suspend fun automaticOptions(): BackupOptions =
        preferences.automaticContents.get().options(profileDatabase.getProfiles(includeArchived = true).map { it.id })

    private suspend fun create(
        file: File,
        options: BackupOptions,
        isManual: Boolean,
        onProgress: (BackupCreationProgress) -> Unit,
    ): OutgoingBackup.Details {
        val created = creatorFactory.create(onProgress).backup(DocumentUri(file.toURI().toString()), options)
        return OutgoingBackup.Details(created.createdAt, created.profiles, isManual)
    }

    private fun failed(destinationId: String, message: String?) {
        preferences.lastFailure(destinationId).set(message.orEmpty().ifEmpty { "?" })
    }
}

/** How a destination's delivery ended. */
sealed interface BackupDelivery {
    val outcome: WorkOutcome

    /** Nothing waited for the destination. */
    data object Idle : BackupDelivery {
        override val outcome = WorkOutcome.Done
    }

    data class Delivered(val destination: BackupDestination, val backup: OutgoingBackup.Details) : BackupDelivery {
        override val outcome = WorkOutcome.Done
    }

    /** The destination is owed a backup but isn't ready for one, since [sinceMillis]. */
    data class Waiting(val destination: BackupDestination, val sinceMillis: Long) : BackupDelivery {
        override val outcome = WorkOutcome.RetryLater
    }

    data object Unreachable : BackupDelivery {
        override val outcome = WorkOutcome.RetryLater
    }

    data class Failed(val destination: BackupDestination, val message: String?, val isManual: Boolean) :
        BackupDelivery {
        override val outcome = WorkOutcome.Failed
    }
}
