package tachiyomi.domain.backup.service

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.backup.model.AutomaticBackupContents

class BackupPreferences(
    private val preferenceStore: PreferenceStore,
) {

    val backupInterval: Preference<Int> = preferenceStore.getInt("backup_interval", 12)

    /** The ids of the backup destinations automatic backups go to; the storage location until the person picks. */
    val automaticDestinations: Preference<Set<String>> =
        preferenceStore.getStringSet("backup_destinations", setOf(STORAGE_LOCATION))

    val automaticContents: Preference<AutomaticBackupContents> = preferenceStore.getObjectFromString(
        "backup_contents",
        AutomaticBackupContents(),
        AutomaticBackupContents::encode,
        AutomaticBackupContents::decode,
    )

    /** The destination Create backup saves to, as the person last picked it; empty for a file they choose. */
    val manualDestination: Preference<String> = preferenceStore.getString("backup_manual_destination", "")

    /** How many of this device's backups the destination keeps; the oldest go when a newer one arrives there. */
    fun keep(destinationId: String): Preference<Int> = preferenceStore.getInt("backup_keep_$destinationId", 4)

    /** When the destination last took a backup, in epoch milliseconds; 0 before its first. */
    fun lastBackupAt(destinationId: String): Preference<Long> =
        preferenceStore.getLong(Preference.appStateKey("backup_last_at_$destinationId"), 0L)

    /** How many backups the destination kept after its last one. */
    fun kept(destinationId: String): Preference<Int> =
        preferenceStore.getInt(Preference.appStateKey("backup_kept_$destinationId"), 0)

    /** Why the destination's last automatic backup failed; empty while the last one got there. */
    fun lastFailure(destinationId: String): Preference<String> =
        preferenceStore.getString(Preference.appStateKey("backup_failure_$destinationId"), "")

    /**
     * Since when a backup has been waiting for the destination to be ready for it, in epoch milliseconds; 0 while
     * nothing waits.
     */
    fun waitingSince(destinationId: String): Preference<Long> =
        preferenceStore.getLong(Preference.appStateKey("backup_waiting_since_$destinationId"), 0L)

    /** Whether the person was told the backup waiting for the destination waits long. */
    fun waitingTold(destinationId: String): Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("backup_waiting_told_$destinationId"), false)

    companion object {
        /** The id of the destination that keeps backups in the storage location's automatic backup folder. */
        const val STORAGE_LOCATION: String = "storage-location"
    }
}
