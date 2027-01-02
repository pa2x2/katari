package app.katari.android.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.tachiyomi.data.backup.preferences.AndroidPreferenceBackupStores
import eu.kanade.tachiyomi.data.backup.preferences.AndroidSourcePreferenceBackupStores
import eu.kanade.tachiyomi.data.backup.preferences.PreferenceBackupStores
import eu.kanade.tachiyomi.data.backup.preferences.SourcePreferenceBackupStores

/** Where the shared backup code reads and writes preferences on Android. */
@BindingContainer
interface BackupBindings {
    @Binds
    val AndroidPreferenceBackupStores.preferenceBackupStores: PreferenceBackupStores

    @Binds
    val AndroidSourcePreferenceBackupStores.sourcePreferenceBackupStores: SourcePreferenceBackupStores
}
