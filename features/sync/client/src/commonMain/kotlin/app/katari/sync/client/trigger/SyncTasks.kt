package app.katari.sync.client.trigger

import app.katari.core.work.BackgroundTask
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

/** Sync's background work that shows nothing while it runs. */
@ContributesTo(AppScope::class)
@BindingContainer
object SyncTasks {
    @Provides
    @IntoMap
    @StringKey(SyncBackgroundWork.PERIODIC_WORK_NAME)
    fun periodic(run: SyncBackgroundRun): BackgroundTask = BackgroundTask { run.periodic() }

    @Provides
    @IntoMap
    @StringKey(SyncBackgroundWork.HAND_OFF_WORK_NAME)
    fun handOff(run: SyncBackgroundRun): BackgroundTask = BackgroundTask { run.handOff() }

    @Provides
    @IntoMap
    @StringKey(SyncBackgroundWork.HAND_OFF_ON_WIFI_WORK_NAME)
    fun handOffOnWifi(run: SyncBackgroundRun): BackgroundTask = BackgroundTask { run.handOff() }

    @Provides
    @IntoMap
    @StringKey(SyncBackgroundWork.RETRY_WORK_NAME)
    fun retry(run: SyncBackgroundRun): BackgroundTask = BackgroundTask { run.retry() }
}
