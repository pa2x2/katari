package app.katari.upgrade

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.domain.extension.repository.ExtensionStoreRepository
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import app.katari.sync.client.kind.category.MergedCategoryRepair
import app.katari.sync.client.kind.merge.MergeRepair
import app.katari.sync.client.kind.replacement.carry.ProfileMoveCarrying
import app.katari.sync.client.part.ProfileArrivals
import app.katari.sync.client.preference.SyncPreferences
import eu.kanade.domain.base.InstallationPreferences
import eu.kanade.domain.source.feed.FeedStateRepository
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinations
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapSchedule
import tachiyomi.core.common.preference.PlatformPreferenceFiles
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository

/**
 * What the app version migrations read from the graph. Members are resolved when a migration reads them, so startup
 * pays only for what the pending migrations use.
 */
interface MigrationGraph {
    val installationPreferences: InstallationPreferences
    val globalSourcePreferences: GlobalSourcePreferences
    val libraryPreferences: LibraryPreferences
    val downloadPreferences: DownloadPreferences
    val profileStore: ProfileStore
    val profileDatabase: ProfileDatabase
    val preferenceFiles: PlatformPreferenceFiles
    val getCategories: GetCategories
    val categoryRepository: CategoryRepository
    val libraryUpdateRulesRepository: LibraryUpdateRulesRepository
    val extensionStoreRepository: ExtensionStoreRepository
    val libraryUpdateSchedule: LibraryUpdateSchedule
    val backupCreateSchedule: BackupCreateSchedule
    val backupPreferences: BackupPreferences
    val backupDestinations: BackupDestinations

    /** The store of the app's own state, such as the version the app-upgrade migrations last ran for. */
    val preferenceStore: PreferenceStore
    val statisticsRecapSchedule: StatisticsRecapSchedule
    val statisticsRecapRepository: StatisticsRecapRepository
    val feedStateRepository: FeedStateRepository
    val modelArtifactStore: ModelArtifactStore
    val appPrivateDirectories: AppPrivateDirectories
    val mergeRepair: MergeRepair
    val mergedCategoryRepair: MergedCategoryRepair
    val profileMoveCarrying: ProfileMoveCarrying
    val syncPreferences: SyncPreferences
    val profileArrivals: ProfileArrivals
}
