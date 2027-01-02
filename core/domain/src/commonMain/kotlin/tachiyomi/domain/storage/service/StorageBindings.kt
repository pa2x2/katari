package tachiyomi.domain.storage.service

import app.katari.core.metro.AppCoroutineScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.StorageFileResolver

@ContributesTo(AppScope::class)
@BindingContainer
object StorageBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun storagePreferences(folderProvider: FolderProvider, preferenceStore: PreferenceStore): StoragePreferences =
        StoragePreferences(folderProvider, preferenceStore)

    @Provides
    @SingleIn(AppScope::class)
    fun storageManager(
        storageFiles: StorageFileResolver,
        mediaScanner: MediaScanner? = null,
        storagePreferences: StoragePreferences,
        folderProvider: FolderProvider,
        @AppCoroutineScope scope: CoroutineScope,
    ): StorageManager =
        StorageManager(storageFiles, mediaScanner, storagePreferences, folderProvider.ownFolder, scope)
}
