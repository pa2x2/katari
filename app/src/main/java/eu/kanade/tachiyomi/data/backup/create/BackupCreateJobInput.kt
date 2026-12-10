package eu.kanade.tachiyomi.data.backup.create

import androidx.work.Data
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.storage.DocumentUri

internal fun BackupCreateInput.toWorkData(): Data = Data.Builder()
    .putAll(encode())
    .putBoolean(BackupCreateJob.IS_AUTO_BACKUP_KEY, false)
    .build()

/**
 * The [BackupCreateInput] of a [BackupCreateJob] the person started, with input [data], which may have been queued by
 * an older version: those kept the options and profiles as typed arrays and a document under a key of their own.
 */
internal fun backupCreateInputOf(data: Data): BackupCreateInput? {
    val oldOptions = data.getBooleanArray(OLD_OPTIONS_KEY) ?: return BackupCreateInput.decode(data.texts())
    val target = data.getString(OLD_DESTINATION_KEY)?.let(BackupTarget::Destination)
        ?: data.getString(OLD_LOCATION_URI_KEY)?.let { BackupTarget.Document(DocumentUri(it)) }
        ?: return null
    val profileIds = data.getLongArray(OLD_PROFILES_KEY)?.toSet()
    return BackupCreateInput(target, BackupOptions.fromBooleanArray(oldOptions, profileIds))
}

private fun Data.texts(): Map<String, String> {
    return keyValueMap.entries.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
}

private const val OLD_LOCATION_URI_KEY = "location_uri"
private const val OLD_DESTINATION_KEY = "destination"
private const val OLD_OPTIONS_KEY = "options"
private const val OLD_PROFILES_KEY = "profiles"
