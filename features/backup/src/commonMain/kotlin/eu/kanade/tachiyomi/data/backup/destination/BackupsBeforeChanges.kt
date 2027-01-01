package eu.kanade.tachiyomi.data.backup.destination

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.History
import app.katari.profiles.core.ProfileDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.*
import java.io.File

/** Backs up what is here before something replaces or deletes a lot of it, such as a restore or a profile's deletion. */
fun interface BackupBeforeChange {
    /** Makes the backup, of the profile [profileUuid] or of every profile when null, and returns whether it could. */
    suspend fun make(profileUuid: String?): Boolean
}

/**
 * The backups Katari makes by itself before it changes a lot at once ([BackupBeforeChange]), whatever the person chose
 * for automatic backups. They stay in the app's own files, so one is made without a storage location or a network.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<BackupBeforeChange>())
class BackupsBeforeChanges(
    private val workingFiles: BackupWorkingFiles,
    private val creatorFactory: BackupCreator.Factory,
    private val profileDatabase: ProfileDatabase,
) : BackupHolder, BackupBeforeChange {
    override val id = "before-changes"
    override val name = MR.strings.backups_before_changes
    override val icon = MaterialSymbols.Rounded.History
    override val backupsNote = MR.strings.backups_before_changes_note

    private val making = Mutex()

    override suspend fun make(profileUuid: String?): Boolean = withContext(Dispatchers.IO) {
        val profileIds = profileUuid?.let { setOf(profileDatabase.getProfileByUuid(it)?.id ?: return@withContext true) }
        making.withLock {
            val unfinished = File(folder(), "unfinished")
            try {
                val made = creatorFactory.create {}
                    .backup(DocumentUri(unfinished.toURI().toString()), BackupOptions(profileIds = profileIds))
                check(unfinished.renameTo(File(folder(), "${made.createdAt}$SUFFIX"))) { "Couldn't keep the backup" }
                files().drop(KEEP).forEach(File::delete)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Couldn't back up before a change" }
                false
            }
        }
    }

    override suspend fun backups(): List<StoredBackup> = withContext(Dispatchers.IO) {
        files().map { StoredBackup(id = it.name, madeAt = it.madeAt, size = it.length()) }
    }

    override suspend fun fetch(backup: StoredBackup) = DocumentUri(File(folder(), backup.id).toURI().toString())

    override suspend fun delete(backup: StoredBackup) {
        withContext(Dispatchers.IO) { File(folder(), backup.id).delete() }
    }

    private fun files(): List<File> =
        folder().listFiles { file -> file.name.endsWith(SUFFIX) }.orEmpty().sortedByDescending { it.madeAt }

    private val File.madeAt: Long get() = name.removeSuffix(SUFFIX).toLongOrNull() ?: 0

    private fun folder(): File = workingFiles.beforeChangesDirectory.toFile().also { it.mkdirs() }

    private companion object {
        const val SUFFIX = ".tachibk"

        /** Enough that trying one backup after another doesn't push out the state before the first. */
        const val KEEP = 10
    }
}
