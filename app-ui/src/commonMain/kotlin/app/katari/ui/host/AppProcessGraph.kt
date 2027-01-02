package app.katari.ui.host

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.StartupWarmup
import app.katari.missingextensions.otherdevices.AskedUninstalls
import app.katari.profiles.lock.ActiveProfileLock
import app.katari.sync.client.capture.SyncCapture
import app.katari.sync.client.extension.InstalledExtensionLog
import app.katari.sync.client.restore.RestoreStamping
import app.katari.sync.client.trigger.SyncTriggers
import app.katari.sync.ui.notice.SyncNotices
import app.katari.ui.automaticcheck.AutomaticChecks
import app.katari.ui.buildinfo.AppBuild
import app.katari.ui.telemetry.AppStateReader
import app.katari.upgrade.MigrationGraph
import dev.zacsweers.metro.Multibinds
import eu.kanade.domain.base.OnboardingPreferences
import eu.kanade.tachiyomi.core.security.PrivacyPreferences
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.stats.recap.delivery.OpenedYearRecapNotice
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.data.Database
import tachiyomi.data.source.language.SourceLanguageRecord
import tachiyomi.domain.source.service.SourceManager

/** What [AppProcessStart] reads from the graph of the platform it starts. */
interface AppProcessGraph : MigrationGraph {
    @AppCoroutineScope
    val appScope: CoroutineScope

    val appBuild: AppBuild
    val appPresence: AppPresence
    val activeProfileLock: ActiveProfileLock
    val networkPreferences: NetworkPreferences
    val privacyPreferences: PrivacyPreferences
    val onboardingPreferences: OnboardingPreferences

    val logDestinations: LogDestinations
    val networkHelper: NetworkHelper
    val sourceManager: SourceManager
    val database: Database
    val startupWarmups: Set<StartupWarmup>
    val syncCapture: SyncCapture
    val restoreStamping: RestoreStamping
    val syncTriggers: SyncTriggers
    val syncNotices: SyncNotices
    val openedYearRecapNotice: OpenedYearRecapNotice
    val automaticChecks: AutomaticChecks
    val installedExtensionLog: InstalledExtensionLog
    val askedUninstalls: AskedUninstalls
    val appStateReader: AppStateReader
    val sourceLanguageRecord: SourceLanguageRecord

    /**
     * Profile copy and backup derive preference ownership from every registered owner, so owners register at startup
     * instead of when their module is first used. Building the set is what registers them.
     */
    val profilePreferenceOwners: Set<InstalledProfilePreferenceOwner<*>>

    @Multibinds(allowEmpty = true)
    fun startupWarmupContributions(): Set<StartupWarmup>

    @Multibinds(allowEmpty = true)
    fun profilePreferenceOwnerContributions(): Set<InstalledProfilePreferenceOwner<*>>
}
