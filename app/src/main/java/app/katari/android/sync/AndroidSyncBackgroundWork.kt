package app.katari.android.sync

import android.app.ActivityManager
import android.app.Application
import android.content.Intent
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.workDataOf
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.BACKOFF
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.HAND_OFF_ON_WIFI_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.HAND_OFF_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.LOCAL_TITLES_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.LONG_RUN_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.PERIODIC_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.RETRY_WORK_NAME
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.enqueueUniquePeriodicWorkFromCurrentClock
import eu.kanade.tachiyomi.util.system.setBackoffCriteria
import eu.kanade.tachiyomi.util.system.workManager
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

/**
 * Sync's background work as WorkManager jobs, which also run while the app is closed. The hand-off is ordinary
 * one-time work: expedited work would need a foreground notification below Android 12, for a run of a few seconds. A
 * long run and the sending of local titles go in the foreground with a progress notification, since they can take many
 * minutes.
 */
@Inject
class AndroidSyncBackgroundWork(private val application: Application) : SyncBackgroundWork {
    override fun keepConnected(connected: Boolean) {
        val intent = Intent(application, InstantSyncService::class.java)
        if (!connected) {
            application.stopService(intent)
            return
        }
        try {
            ContextCompat.startForegroundService(application, intent)
        } catch (e: IllegalStateException) {
            // Android 12 and later refuse it from the background unless battery optimisation is off; the app's next
            // opening starts it.
            logcat(LogPriority.WARN, e) { "Instant sync not started" }
        }
    }

    override suspend fun schedulePeriodic(enabled: Boolean, every: Duration) {
        if (!enabled) {
            application.workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<SyncJob>(every.inWholeMinutes, TimeUnit.MINUTES)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.PERIODIC))
            .addTag(PERIODIC_WORK_NAME)
            .build()
        application.workManager.enqueueUniquePeriodicWorkFromCurrentClock(
            PERIODIC_WORK_NAME,
            // Keeps the schedule's start, taking a new interval
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    override fun handOff() {
        val request = OneTimeWorkRequestBuilder<SyncJob>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.HAND_OFF))
            .setBackoffCriteria(BACKOFF)
            .addTag(HAND_OFF_WORK_NAME)
            .build()
        application.workManager.enqueueUniqueWork(HAND_OFF_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun handOffOnWifi() {
        val request = OneTimeWorkRequestBuilder<SyncJob>()
            .setConstraints(onWifi())
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.HAND_OFF))
            .setBackoffCriteria(BACKOFF)
            .addTag(HAND_OFF_ON_WIFI_WORK_NAME)
            .build()
        application.workManager.enqueueUniqueWork(HAND_OFF_ON_WIFI_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun retry() {
        val request = OneTimeWorkRequestBuilder<SyncJob>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.RETRY))
            .setBackoffCriteria(BACKOFF)
            .addTag(RETRY_WORK_NAME)
            .build()
        application.workManager.enqueueUniqueWork(RETRY_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun longRun(onMetered: Boolean) {
        val request = OneTimeWorkRequestBuilder<SyncJob>()
            .setConstraints(if (onMetered) Constraints(requiredNetworkType = NetworkType.CONNECTED) else onWifi())
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.LONG_RUN))
            .setBackoffCriteria(BACKOFF)
            .addTag(LONG_RUN_WORK_NAME)
            .build()
        application.workManager.enqueueUniqueWork(LONG_RUN_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /**
     * A Wi-Fi network, as the run tells it apart ([app.katari.core.platform.network.NetworkState.countsAsWifi]):
     * Wi-Fi the system calls metered, such as a phone's hotspot, counts, and Ethernet doesn't, where a run would only
     * wait for Wi-Fi and end the work.
     */
    private fun onWifi(): Constraints {
        val wifi = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        // The network type stands in only below Android 9, which the app doesn't run on
        return Constraints.Builder().setRequiredNetworkRequest(wifi, NetworkType.UNMETERED).build()
    }

    override fun dropLongRun() {
        application.workManager.cancelUniqueWork(LONG_RUN_WORK_NAME)
    }

    override fun sendLocalTitles() {
        val request = OneTimeWorkRequestBuilder<SyncJob>()
            .setConstraints(onWifi())
            .setInputData(workDataOf(SyncJob.KIND to SyncJob.LOCAL_TITLES))
            .setBackoffCriteria(BACKOFF)
            .addTag(LOCAL_TITLES_WORK_NAME)
            .build()
        application.workManager.enqueueUniqueWork(LOCAL_TITLES_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun dropLocalTitles() {
        application.workManager.cancelUniqueWork(LOCAL_TITLES_WORK_NAME)
    }

    override fun allowsBackgroundSync(): Boolean {
        val powerSaving = application.getSystemService<PowerManager>()?.isPowerSaveMode == true
        val restricted = application.getSystemService<ActivityManager>()?.isBackgroundRestricted == true
        return !powerSaving && !restricted
    }
}
