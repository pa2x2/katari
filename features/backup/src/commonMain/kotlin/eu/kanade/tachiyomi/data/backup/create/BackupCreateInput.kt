package eu.kanade.tachiyomi.data.backup.create

import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.storage.DocumentUri

/** A backup the person started, as the platform's background work keeps it until the backup ends. */
data class BackupCreateInput(val target: BackupTarget, val options: BackupOptions) {
    /** This input as text; work queued with it stays queued across app updates, so the keys never change. */
    fun encode(): Map<String, String> = buildMap {
        when (target) {
            is BackupTarget.Document -> put(KEY_URI, target.uri.value)
            is BackupTarget.Destination -> put(KEY_DESTINATION, target.id)
        }
        put(KEY_OPTIONS, options.asBooleanArray().joinToString(",") { if (it) "1" else "0" })
        options.profileIds?.let { put(KEY_PROFILES, it.joinToString(",")) }
    }

    companion object {
        /** The input [encode] gave [encoded], or null when it names no target or options. */
        fun decode(encoded: Map<String, String>): BackupCreateInput? {
            val target = encoded[KEY_URI]?.let { BackupTarget.Document(DocumentUri(it)) }
                ?: encoded[KEY_DESTINATION]?.let(BackupTarget::Destination)
                ?: return null
            val flags = encoded[KEY_OPTIONS]?.split(',')?.map { it == "1" }?.toBooleanArray() ?: return null
            val profiles = encoded[KEY_PROFILES]?.split(',')?.mapNotNull(String::toLongOrNull)?.toSet()
            return BackupCreateInput(target, BackupOptions.fromBooleanArray(flags, profiles))
        }

        private const val KEY_URI = "uri"
        private const val KEY_DESTINATION = "destination"
        private const val KEY_OPTIONS = "options"
        private const val KEY_PROFILES = "profiles"
    }
}
