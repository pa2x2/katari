package tachiyomi.domain.storage.service

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.storage.FolderProvider

class StoragePreferences(
    folderProvider: FolderProvider,
    preferenceStore: PreferenceStore,
) {

    /** Holds the platform's default folder until the user picks one, which the settings show as no location set. */
    val baseStorageDirectory: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("storage_dir"),
        folderProvider.path(),
    )

    /** What the downloads folder held, in bytes, when it was last counted; -1 until it is, in each location anew. */
    val downloadsSize: Preference<Long> =
        preferenceStore.getLong(Preference.appStateKey("downloads_size"), NOT_COUNTED)

    /**
     * The storage location the user picked, or the app's own folder where the device has no folder picker: the only
     * folder the app may write into, null until there is one. Work that runs before onboarding's storage step, such as
     * the first automatic backup, would otherwise fill the default folder wherever it happens to exist, although the
     * user goes on to pick another.
     */
    fun pickedStorageDirectory(): String? = baseStorageDirectory.takeIf { it.isSet() }?.get()

    fun pickedStorageDirectoryChanges(): Flow<String?> = baseStorageDirectory.changes().map { pickedStorageDirectory() }

    private companion object {
        const val NOT_COUNTED = -1L
    }
}
