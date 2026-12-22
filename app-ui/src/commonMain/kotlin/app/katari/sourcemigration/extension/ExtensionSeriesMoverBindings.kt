package app.katari.sourcemigration.extension

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.StartupWarmup
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.profiles.core.ProfileStore
import app.katari.sourcemigration.session.SourceMigrationSessionStore
import app.katari.sourcemigration.work.SourceMigrationWorkScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreStatus
import eu.kanade.tachiyomi.extension.ExtensionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.repository.EntryRepository

@ContributesTo(AppScope::class)
@BindingContainer
object ExtensionSeriesMoverBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun extensionSeriesMover(
        entryRepository: EntryRepository,
        networkToLocalEntry: NetworkToLocalEntry,
        migration: EntryMigrationFeature,
        sessions: SourceMigrationSessionStore,
        handler: DatabaseHandler,
        scheduler: SourceMigrationWorkScheduler,
        connectivity: NetworkConnectivity,
    ): ExtensionSeriesMover = ExtensionSeriesMover(
        entryRepository = entryRepository,
        networkToLocalEntry = networkToLocalEntry,
        migration = migration,
        sessions = sessions,
        versions = SourceMigratorVersionStore(handler),
        scheduler = scheduler,
        connectivity = connectivity,
    )

    /**
     * Series move when the app starts, when an extension is installed or updated, and once a backup is restored, which
     * can bring series back to where they were. The other profiles' move when they are switched to.
     */
    @Provides
    @IntoSet
    internal fun moveSeriesWithTheirExtensions(
        mover: () -> ExtensionSeriesMover,
        extensionManager: () -> ExtensionManager,
        profileStore: ProfileStore,
        restore: BackupRestoreStatus,
        @AppCoroutineScope scope: CoroutineScope,
    ): StartupWarmup = StartupWarmup {
        scope.launch {
            combine(
                extensionManager().loadedExtensionsFlow
                    .distinctUntilChangedBy { extensions -> extensions.map { it.pkgName to it.versionCode } },
                profileStore.currentProfileIdFlow.distinctUntilChanged(),
                restore.state.map { it is BackupRestoreStatus.State.Running }.distinctUntilChanged(),
                ::Triple,
            ).collectLatest { (extensions, profileId, isRestoring) ->
                if (!isRestoring && extensions.any { it.migrators != null }) mover().move(profileId, extensions)
            }
        }
    }
}
