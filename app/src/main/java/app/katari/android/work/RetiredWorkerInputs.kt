package app.katari.android.work

import androidx.work.Data
import app.katari.core.work.workmanager.RetiredWork
import app.katari.core.work.workmanager.RetiredWorker
import app.katari.sync.client.trigger.SyncBackgroundWork
import eu.kanade.tachiyomi.data.backup.create.BackupCreateInput
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.MetadataUpdateTask
import eu.kanade.tachiyomi.data.library.queue.LibraryUpdateWorkChain
import eu.kanade.tachiyomi.data.library.schedule.AutomaticLibraryUpdateTask
import eu.kanade.tachiyomi.data.library.schedule.LibraryUnlockCheckTask
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.library.service.MetadataUpdateRunner
import tachiyomi.domain.storage.DocumentUri

/*
 * How the retired workers whose input isn't what their task reads today kept it. Work they queued can wait through any
 * number of app updates, so the names and keys here stay as they were released.
 */

/** Every value as text; numbers and flags kept typed read the same that way. */
internal fun Data.asText(): Map<String, String> =
    keyValueMap.entries.mapNotNull { (key, value) -> value?.let { key to it.toString() } }.toMap()

/** One worker for all of sync, told by its input which run to make. */
internal val RetiredSyncJob = RetiredWorker { data, _ ->
    RetiredWork(
        when (data.getString("kind")) {
            "handOff" -> SyncBackgroundWork.HAND_OFF_WORK_NAME
            "retry" -> SyncBackgroundWork.RETRY_WORK_NAME
            "longRun" -> SyncBackgroundWork.LONG_RUN_WORK_NAME
            "localTitles" -> SyncBackgroundWork.LOCAL_TITLES_WORK_NAME
            else -> SyncBackgroundWork.PERIODIC_WORK_NAME
        },
    )
}

/** Made automatic backups as well as the user's, whose options and profiles it first kept as arrays. */
internal val RetiredBackupCreateJob = RetiredWorker { data, _ ->
    if (data.getBoolean("is_auto_backup", true)) {
        return@RetiredWorker RetiredWork(BackupCreateSchedule.AUTOMATIC_WORK_NAME)
    }
    val input = data.getBooleanArray("options")
        ?.let { options ->
            val target = data.getString("destination")?.let(BackupTarget::Destination)
                ?: data.getString("location_uri")?.let { BackupTarget.Document(DocumentUri(it)) }
                ?: return@RetiredWorker null
            val profileIds = data.getLongArray("profiles")?.toSet()
            BackupCreateInput(target, BackupOptions.fromBooleanArray(options, profileIds)).encode()
        }
        ?: data.asText()
    RetiredWork(BackupCreateSchedule.MANUAL_WORK_NAME, input)
}

/** First kept the document under a key of its own, and the options and profiles as arrays. */
internal val RetiredBackupRestoreJob = RetiredWorker { data, _ ->
    val input = data.getBooleanArray("options")
        ?.let { flags ->
            val uri = data.getString("location_uri")?.let(::DocumentUri) ?: return@RetiredWorker null
            val options = RestoreOptions.fromBooleanArray(
                flags,
                data.getNullableStringArray("profiles")?.filterNotNullTo(mutableSetOf()),
                data.getBoolean("roll_back_account", false),
                data.keyValueMap["new_profile"] as? Long,
            )
            BackupRestoreInput(uri, options, data.getBoolean("sync", false)).encode()
        }
        ?: data.asText()
    RetiredWork(BackupRestoreRunner.WORK_NAME, input)
}

/**
 * Updates queued before there were profiles name none, so they run for the active one. Which of them are automatic was
 * first told by a tag.
 */
internal class RetiredLibraryUpdateJob(private val activeProfileProvider: ActiveProfileProvider) : RetiredWorker {
    override val queuedKind = LibraryUpdateWorkChain.WORK_NAME

    override fun read(data: Data, tags: Set<String>): RetiredWork? {
        val ofActiveProfile = LibraryUpdateInput(activeProfileProvider.activeProfileId).encode()
        val input = LibraryUpdateInput.decode(ofActiveProfile + data.asText()) ?: return null
        val automatic = input.automatic || "LibraryUpdate-auto" in tags
        return RetiredWork(LibraryUpdateWorkChain.WORK_NAME, input.copy(automatic = automatic).encode())
    }

    override fun queuedInput(tags: Set<String>): Map<String, String> =
        tags.numberAfter("LibraryUpdate-profile-")?.let { LibraryUpdateInput(it).encode() }.orEmpty()

    override fun queuedAt(tags: Set<String>): Long? = tags.numberAfter("LibraryUpdate-queued-")

    private fun Set<String>.numberAfter(prefix: String): Long? =
        firstNotNullOfOrNull { tag -> tag.removePrefix(prefix).takeIf { it != tag }?.toLongOrNull() }
}

/** Queued a profile's automatic update, or made its unlock check when its input asked for that. */
internal val RetiredLibraryAutoUpdateTrigger = RetiredWorker { data, _ ->
    val isUnlockCheck = data.getBoolean("unlock_check", false)
    RetiredWork(if (isUnlockCheck) LibraryUnlockCheckTask.KIND else AutomaticLibraryUpdateTask.KIND, data.asText())
}

/** First refreshed the active profile's library without naming it. */
internal class RetiredMetadataUpdateJob(private val activeProfileProvider: ActiveProfileProvider) : RetiredWorker {
    override fun read(data: Data, tags: Set<String>) = RetiredWork(
        MetadataUpdateRunner.WORK_NAME,
        MetadataUpdateTask.inputOf(activeProfileProvider.activeProfileId) + data.asText(),
    )
}
