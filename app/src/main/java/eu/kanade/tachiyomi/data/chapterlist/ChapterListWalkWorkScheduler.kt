package eu.kanade.tachiyomi.data.chapterlist

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.util.system.setBackoffCriteria
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.domain.entry.interactor.WalkPendingChapterLists
import tachiyomi.domain.entry.service.ChapterListWalkScheduler
import tachiyomi.domain.entry.service.ChapterListWalkScheduler.Companion.WORK_NAME

@Inject
@SingleIn(AppScope::class)
class ChapterListWalkWorkScheduler(private val application: Application) : ChapterListWalkScheduler {
    override fun schedule(restart: Boolean) {
        val request = OneTimeWorkRequestBuilder<ChapterListWalkJob>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setBackoffCriteria(WalkPendingChapterLists.BACKOFF)
            .addTag(WORK_NAME)
            .build()
        val policy = if (restart) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE
        application.workManager.enqueueUniqueWork(WORK_NAME, policy, request)
    }
}
