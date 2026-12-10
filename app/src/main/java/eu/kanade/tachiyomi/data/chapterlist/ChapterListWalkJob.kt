package eu.kanade.tachiyomi.data.chapterlist

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.toResult
import tachiyomi.domain.entry.interactor.WalkPendingChapterLists

/** Runs [WalkPendingChapterLists] for WorkManager, which keeps it across restarts and retries it with backoff. */
class ChapterListWalkJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var walkPendingChapterLists: WalkPendingChapterLists

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)
        return walkPendingChapterLists.await(runAttemptCount).toResult()
    }
}
