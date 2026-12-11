package eu.kanade.tachiyomi.data.statistics

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapDue
import eu.kanade.tachiyomi.util.system.toResult

/** Runs the daily [StatisticsRecapDue] check for the active profile. */
class StatisticsRecapNotificationJob(context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph = context.appGraph

    override suspend fun doWork(): Result {
        return graph.statisticsRecapDue.postDue(graph.activeProfileProvider.activeProfileId).toResult()
    }
}
