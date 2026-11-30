package app.katari.desktop.backup

import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.storage.DocumentUri

/** A backup the user started, as [app.katari.desktop.work.PersistedWork] keeps it until the backup ends. */
internal object BackupCreateInput {
    private const val KEY_URI = "uri"
    private const val KEY_DESTINATION = "destination"
    private const val KEY_OPTIONS = "options"
    private const val KEY_PROFILES = "profiles"

    fun encode(target: BackupTarget, options: BackupOptions): Map<String, String> = buildMap {
        when (target) {
            is BackupTarget.Document -> put(KEY_URI, target.uri.value)
            is BackupTarget.Destination -> put(KEY_DESTINATION, target.id)
        }
        put(KEY_OPTIONS, options.asBooleanArray().joinToString(",") { if (it) "1" else "0" })
        options.profileIds?.let { put(KEY_PROFILES, it.joinToString(",")) }
    }

    fun decode(input: Map<String, String>): Pair<BackupTarget, BackupOptions>? {
        val target = input[KEY_URI]?.let { BackupTarget.Document(DocumentUri(it)) }
            ?: input[KEY_DESTINATION]?.let(BackupTarget::Destination)
            ?: return null
        val flags = input[KEY_OPTIONS]?.split(',')?.map { it == "1" }?.toBooleanArray() ?: return null
        val profiles = input[KEY_PROFILES]?.split(',')?.mapNotNull(String::toLongOrNull)?.toSet()
        return target to BackupOptions.fromBooleanArray(flags, profiles)
    }
}
