package app.katari.backup.googledrive.account

import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.Preference

/**
 * This device's Google Drive set-up. App state, so a backup restored on another device never carries the account or
 * the folders there.
 */
@Inject
class GoogleDrivePreferences(profileStore: ProfileStore) {
    private val store = profileStore.basePreferenceStore()

    /** The signed-in account's address; empty while signed out. */
    val account: Preference<String> = store.getString(Preference.appStateKey("google_drive_account"))

    /** Whether Google stopped taking this device's sign-in, so the person has to sign in again. */
    val accessRemoved: Preference<Boolean> =
        store.getBoolean(Preference.appStateKey("google_drive_access_removed"), false)

    /** The name of the Katari folder in My Drive, as the person last gave it. */
    val folderName: Preference<String> =
        store.getString(Preference.appStateKey("google_drive_folder_name"), DEFAULT_FOLDER_NAME)

    /** Drive's ids of the Katari folder and of this device's folder in it; empty until made. */
    val folderId: Preference<String> = store.getString(Preference.appStateKey("google_drive_folder_id"))
    val deviceFolderId: Preference<String> = store.getString(Preference.appStateKey("google_drive_device_folder_id"))

    /** The name this device's folder has in Drive, which falls behind the device's name until Drive renames it. */
    val deviceFolderName: Preference<String> =
        store.getString(Preference.appStateKey("google_drive_device_folder_name"))

    companion object {
        const val DEFAULT_FOLDER_NAME = "Katari backups"
    }
}
