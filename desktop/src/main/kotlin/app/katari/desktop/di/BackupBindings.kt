package app.katari.desktop.di

import app.katari.extension.runtime.jvm.preferences.DesktopSourcePreferenceBackupStores
import app.katari.extension.runtime.jvm.preferences.DesktopSourcePreferenceFileStore
import app.katari.profiles.sourcepreferences.SourcePreferenceFiles
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.preferences.FilePreferenceBackupStores
import eu.kanade.tachiyomi.data.backup.preferences.PreferenceBackupStores
import eu.kanade.tachiyomi.data.backup.preferences.SourcePreferenceBackupStores
import tachiyomi.domain.source.service.SourceManager

@BindingContainer
interface BackupBindings {
    @Binds
    val FilePreferenceBackupStores.preferenceBackupStores: PreferenceBackupStores

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun sourcePreferenceBackupStores(
            sourceManager: SourceManager,
            sourcePreferenceFiles: SourcePreferenceFiles,
            fileStore: DesktopSourcePreferenceFileStore,
        ): SourcePreferenceBackupStores = DesktopSourcePreferenceBackupStores(
            sourceManager,
            sourcePreferenceFiles,
            fileStore,
        )
    }
}
