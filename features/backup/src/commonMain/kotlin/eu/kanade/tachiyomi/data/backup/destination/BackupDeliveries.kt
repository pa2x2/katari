package eu.kanade.tachiyomi.data.backup.destination

import app.katari.profiles.core.ProfileDatabase
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.BackupCreationReporter
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.domain.work.WorkOutcome
import java.io.File
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Gets backups to their destinations, the same on every platform; the platforms' background work only runs these
 * passes, which tell the person how they went through [reporter].
 *
 * An automatic backup is made once for every picked destination that is ready for it and copied into each one's
 * [BackupOutbox]. Each destination then gets its own delivery, which retries on its own, so a server that can't be
 * reached never holds up the storage location. A picked destination that isn't ready yet is owed a backup, which its
 * delivery makes once it is.
 */
@OptIn(ExperimentalAtomicApi::class)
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
    // Restoring sets up the automatic backups again, through the schedule.
    private val restoreRunner: Lazy<BackupRestoreRunner>,
    private val reporter: BackupCreationReporter,
) {
    /**
     * The destinations a backup is under way for: from when one is asked for or being made for them until their
     * delivery took it there or stopped for now. A backup made for a destination stays under way while its delivery
     * waits to run, such as for a network, so the gap between the two passes never reads as done. Held in memory only.
     */
    val underWay: StateFlow<Set<String>>
        field = MutableStateFlow(emptySet<String>())

    // Backups being made now. Their progress shares one notice, so only the last of them to end takes it down.
    private val making = AtomicInt(0)

    /** A backup with what automatic backups hold, which goes to [destinationId] now; under way from the call. */
    suspend fun backUpNow(destinationId: String) {
        val options = automaticOptions() ?: return
        underWay.update { it + destinationId }
        schedule.value.startNow(BackupTarget.Destination(destinationId), options)
    }

    /**
     * One automatic backup, made for the destinations the person picked; run again later while a restore runs, which
     * would leave the backup holding a library half restored. [beforeBackup] runs only once one is due, as the work
     * that makes it shows itself, such as an Android foreground notification.
     */
    suspend fun backUpAutomatically(beforeBackup: suspend () -> Unit = {}): WorkOutcome {
        if (restoreRunner.value.isRunning()) return WorkOutcome.RetryLater
        val picked = preferences.automaticDestinations.get().mapNotNull { destinations[it] }
        val options = automaticOptions()
        if (picked.isEmpty() || options == null) return WorkOutcome.Done
        beforeBackup()
        picked.forEach { outbox.setOwed(it.id, true) }

        val ready = picked.filter { readinessOf(it) == BackupReadiness.Ready }
        if (ready.isNotEmpty()) {
            val file = outbox.newFile()
            underWay.update { it + ready.map(BackupDestination::id) }
            try {
                val details = create(file, options, isManual = false)
                outbox.putCopies(ready.map { it.id }, file, details)
                ready.forEach { outbox.setOwed(it.id, false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Creating the automatic backup failed" }
                underWay.update { it - ready.map(BackupDestination::id).toSet() }
                ready.forEach { failed(it.id, e.message) }
            } finally {
                file.delete()
            }
        }
        picked.forEach { schedule.value.deliver(it.id, it.needsNetwork) }
        return WorkOutcome.Done
    }

    /** A backup the person made; one for a destination is told of by its delivery, which this queues. */
    suspend fun backUpManually(target: BackupTarget, options: BackupOptions): WorkOutcome = try {
        when (target) {
            is BackupTarget.Destination -> backUpInto(target.id, options)
            is BackupTarget.Document -> {
                val document = makeBackup { it.backup(target.uri, options) }.uri
                logcat(LogPriority.INFO) { "Created the backup ${document.value}" }
                reporter.onBackupCreated(document)
            }
        }
        WorkOutcome.Done
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Creating the backup failed" }
        reporter.onBackupFailed(e.message)
        WorkOutcome.Failed
    }

    private suspend fun backUpInto(destinationId: String, options: BackupOptions) {
        underWay.update { it + destinationId }
        // Its delivery ends what is under way, so only a backup that never got to the outbox ends it here
        try {
            val destination = checkNotNull(destinations[destinationId]) { "No backup destination $destinationId" }
            val file = outbox.newFile()
            try {
                outbox.put(destinationId, file, create(file, options, isManual = true))
            } finally {
                file.delete()
            }
            schedule.value.deliver(destinationId, destination.needsNetwork)
        } catch (e: Throwable) {
            underWay.update { it - destinationId }
            throw e
        }
    }

    /**
     * Takes the newest backup waiting for [destinationId] there, making the backup it is owed first once it is ready
     * for one.
     */
    suspend fun deliver(destinationId: String): WorkOutcome {
        val delivery = try {
            deliverNewest(destinationId)
        } finally {
            underWay.update { it - destinationId }
        }
        reporter.onDelivery(delivery)
        return delivery.outcome
    }

    private suspend fun deliverNewest(destinationId: String): BackupDelivery {
        val destination = destinations[destinationId] ?: run {
            outbox.clear(destinationId)
            return BackupDelivery.Idle
        }
        val backup = outbox.newest(destinationId) ?: run {
            if (!outbox.isOwed(destinationId)) return BackupDelivery.Idle
            when (val readiness = readinessOf(destination)) {
                null -> return BackupDelivery.Unreachable
                is BackupReadiness.Waiting -> return waiting(destination, readiness.reason)
                BackupReadiness.Ready -> Unit
            }
            val options = automaticOptions() ?: run {
                outbox.setOwed(destinationId, false)
                return BackupDelivery.Idle
            }
            underWay.update { it + destinationId }
            try {
                owedBackup(destinationId, options)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Creating the backup for $destinationId failed" }
                outbox.setOwed(destinationId, false)
                failed(destinationId, e.message)
                return BackupDelivery.Failed(destination, e.message, isManual = false)
            }
        }
        underWay.update { it + destinationId }
        return try {
            destination.save(backup, preferences.keep(destinationId).get())
            outbox.remove(backup)
            preferences.lastBackupAt(destinationId).set(Clock.System.now().toEpochMilliseconds())
            countKept(destination)
            preferences.lastFailure(destinationId).delete()
            preferences.waitingSince(destinationId).delete()
            preferences.waitingTold(destinationId).delete()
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

    private suspend fun owedBackup(destinationId: String, options: BackupOptions): OutgoingBackup {
        val file = outbox.newFile()
        try {
            outbox.put(destinationId, file, create(file, options, isManual = false))
        } finally {
            file.delete()
        }
        outbox.setOwed(destinationId, false)
        return checkNotNull(outbox.newest(destinationId)) { "The backup made for $destinationId is gone" }
    }

    /** Deletes [backup] from where [destinationId] keeps it, which then may keep one fewer of this device's. */
    suspend fun delete(destinationId: String, backup: StoredBackup) {
        val destination = checkNotNull(destinations[destinationId]) { "No backup destination $destinationId" }
        destination.delete(backup)
        countKept(destination)
    }

    private suspend fun countKept(destination: BackupDestination) {
        preferences.kept(destination.id).set(destination.backups().count { it.isOwn })
    }

    /**
     * The destination is owed a backup it isn't ready for; the person hears of it once it has waited [TELL_AFTER]. A
     * failure of an older backup no longer says how the destination stands.
     */
    private fun waiting(destination: BackupDestination, reason: StringResource): BackupDelivery.Waiting {
        preferences.lastFailure(destination.id).delete()
        val now = Clock.System.now().toEpochMilliseconds()
        val waitingSince = preferences.waitingSince(destination.id)
        val since = waitingSince.get().takeIf { it > 0 } ?: now.also(waitingSince::set)
        val told = preferences.waitingTold(destination.id)
        val tellNow = !told.get() && now - since >= TELL_AFTER.inWholeMilliseconds
        if (tellNow) told.set(true)
        return BackupDelivery.Waiting(destination, reason, since, tellNow)
    }

    /** Null when the destination can't tell now, such as when asking it failed. */
    private suspend fun readinessOf(destination: BackupDestination): BackupReadiness? = try {
        destination.readiness()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Couldn't tell whether ${destination.id} is ready for a backup" }
        null
    }

    /**
     * What an automatic backup holds now, of the profiles the device has now; null when the person left nothing in it.
     */
    suspend fun automaticOptions(): BackupOptions? = preferences.automaticContents.get()
        .options(profileDatabase.getProfiles(includeArchived = true).map { it.id })
        .takeIf { it.canCreate() && it.profileIds?.isEmpty() != true }

    private suspend fun create(file: File, options: BackupOptions, isManual: Boolean): OutgoingBackup.Details {
        val created = makeBackup { it.backup(DocumentUri(file.toURI().toString()), options) }
        return OutgoingBackup.Details(created.createdAt, created.profiles, isManual)
    }

    private suspend fun <T> makeBackup(backup: suspend (BackupCreator) -> T): T {
        val _ = making.incrementAndFetch()
        try {
            return backup(creatorFactory.create(reporter::onBackupProgress))
        } finally {
            if (making.decrementAndFetch() == 0) reporter.onBackupEnded()
        }
    }

    private fun failed(destinationId: String, message: String?) {
        preferences.lastFailure(destinationId).set(message.orEmpty().ifEmpty { "?" })
    }

    private companion object {
        // A server waits for this device to sync, which a device in use does within a day
        val TELL_AFTER = 1.days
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

    /**
     * The destination is owed a backup but isn't ready for one, for [reason], since [sinceMillis]. [tellNow] when it
     * has waited long enough that the person should hear of it, once per wait.
     */
    data class Waiting(
        val destination: BackupDestination,
        val reason: StringResource,
        val sinceMillis: Long,
        val tellNow: Boolean,
    ) : BackupDelivery {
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
