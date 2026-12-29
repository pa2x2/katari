package eu.kanade.tachiyomi.data.backup.restore

import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.storage.DocumentUri

/** A restore that was started, as the platform's background work keeps it until the restore ends. */
data class BackupRestoreInput(val uri: DocumentUri, val options: RestoreOptions, val sync: Boolean) {
    /** This input as text; work queued with it stays queued across app updates, so the keys never change. */
    fun encode(): Map<String, String> = buildMap {
        put(KEY_URI, uri.value)
        put(KEY_OPTIONS, options.asBooleanArray().joinToString(",") { if (it) "1" else "0" })
        // Profile UUIDs never hold a comma
        options.profileUuids?.let { put(KEY_PROFILES, it.joinToString(",")) }
        put(KEY_SYNC, sync.toString())
        put(KEY_ROLL_BACK_ACCOUNT, options.rollBackAccount.toString())
        put(KEY_BRING_BACK_REMOVED, options.bringBackRemoved.toString())
        options.newProfileId?.let { put(KEY_NEW_PROFILE, it.toString()) }
    }

    companion object {
        /** The input [encode] gave [encoded], or null when it names no backup or options. */
        fun decode(encoded: Map<String, String>): BackupRestoreInput? {
            val uri = encoded[KEY_URI]?.let(::DocumentUri) ?: return null
            val flags = encoded[KEY_OPTIONS]?.split(',')?.map { it == "1" }?.toBooleanArray() ?: return null
            val profiles = encoded[KEY_PROFILES]?.split(',')?.filter(String::isNotEmpty)?.toSet()
            val options = RestoreOptions.fromBooleanArray(
                flags,
                profiles,
                encoded[KEY_ROLL_BACK_ACCOUNT].toBoolean(),
                encoded[KEY_NEW_PROFILE]?.toLongOrNull(),
            ).copy(bringBackRemoved = encoded[KEY_BRING_BACK_REMOVED].toBoolean())
            return BackupRestoreInput(uri, options, encoded[KEY_SYNC].toBoolean())
        }

        private const val KEY_URI = "uri"
        private const val KEY_OPTIONS = "options"
        private const val KEY_PROFILES = "profiles"
        private const val KEY_SYNC = "sync"
        private const val KEY_ROLL_BACK_ACCOUNT = "roll_back_account"
        private const val KEY_BRING_BACK_REMOVED = "bring_back_removed"
        private const val KEY_NEW_PROFILE = "new_profile"
    }
}
