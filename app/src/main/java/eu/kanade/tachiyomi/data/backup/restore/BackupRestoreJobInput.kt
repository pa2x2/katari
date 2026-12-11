package eu.kanade.tachiyomi.data.backup.restore

import androidx.work.Data
import eu.kanade.tachiyomi.util.system.textValues
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.storage.DocumentUri

internal fun BackupRestoreInput.toWorkData(): Data = Data.Builder().putAll(encode()).build()

/**
 * The [BackupRestoreInput] of a [BackupRestoreJob] with input [data], which may have been queued by an older version:
 * those kept the document under a key of their own and the rest as typed values.
 */
internal fun backupRestoreInputOf(data: Data): BackupRestoreInput? {
    val oldOptions = data.getBooleanArray(OLD_OPTIONS_KEY) ?: return BackupRestoreInput.decode(data.textValues())
    val uri = data.getString(OLD_LOCATION_URI_KEY)?.let(::DocumentUri) ?: return null
    val options = RestoreOptions.fromBooleanArray(
        oldOptions,
        data.getNullableStringArray(OLD_PROFILES_KEY)?.filterNotNullTo(mutableSetOf()),
        data.getBoolean(OLD_ROLL_BACK_ACCOUNT_KEY, false),
        data.keyValueMap[OLD_NEW_PROFILE_KEY] as? Long,
    )
    return BackupRestoreInput(uri, options, data.getBoolean(OLD_SYNC_KEY, false))
}

private const val OLD_LOCATION_URI_KEY = "location_uri"
private const val OLD_SYNC_KEY = "sync"
private const val OLD_OPTIONS_KEY = "options"
private const val OLD_PROFILES_KEY = "profiles"
private const val OLD_ROLL_BACK_ACCOUNT_KEY = "roll_back_account"
private const val OLD_NEW_PROFILE_KEY = "new_profile"
