package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences

/**
 * Carries when automatic backups last ran, from before backups had destinations, over as the storage location's last
 * backup, with how many of this install's it keeps. It runs at every upgrade until it finds the old time, since an
 * install can't tell from its version whether it has one.
 */
class BackupDestinationsMigration : Migration {
    override val name = "backup_destinations"
    override val isAlways = true

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val legacy = graph.preferenceStore.getLong(Preference.appStateKey("last_auto_backup_timestamp"), 0L)
        if (!legacy.isSet()) return@withIOContext
        val preferences = graph.backupPreferences
        val lastBackupAt = preferences.lastBackupAt(BackupPreferences.STORAGE_LOCATION)
        if (!lastBackupAt.isSet() && legacy.get() > 0) {
            lastBackupAt.set(legacy.get())
            val storageLocation = graph.backupDestinations[BackupPreferences.STORAGE_LOCATION]
            val kept = try {
                storageLocation?.backups()?.count { it.isOwn }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The count comes with the next backup
                logcat(LogPriority.WARN, e) { "Couldn't count the storage location's backups" }
                null
            }
            kept?.let(preferences.kept(BackupPreferences.STORAGE_LOCATION)::set)
        }
        legacy.delete()
    }
}
