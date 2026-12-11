package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.util.system.toResult

/** Takes what waits for one backup destination there, as [BackupDeliveries.deliver] does; WorkManager retries it. */
class BackupDeliveryJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var deliveries: BackupDeliveries

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)
        val destination = inputData.getString(DESTINATION_KEY) ?: return Result.failure()
        return deliveries.deliver(destination).toResult()
    }

    companion object {
        internal const val DESTINATION_KEY = "destination" // String, the backup destination's id
    }
}
