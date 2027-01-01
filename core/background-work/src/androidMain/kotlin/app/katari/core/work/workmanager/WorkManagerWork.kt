package app.katari.core.work.workmanager

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.QueuedWork
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import androidx.work.ExistingWorkPolicy as WorkManagerPolicy

/**
 * Background work as WorkManager's, which also runs while the app is closed.
 *
 * WorkManager cancels everything queued behind a work that is cancelled, and fails everything behind one that failed.
 * So work is taken out from the inside: a running one ends, a waiting one is marked to end when its turn comes, and
 * both, like one that failed, end as succeeded.
 */
@Inject
@SingleIn(AppScope::class)
class WorkManagerWork(
    private val application: Application,
    private val tasks: Map<String, () -> BackgroundTask>,
    private val foreground: WorkForeground,
    internal val retired: RetiredWorkers,
) : BackgroundWork {
    override val runsWhileClosed = true
    override val offersDeviceConditions = true

    private val workManager: WorkManager
        get() = WorkManager.getInstance(application)

    /** The runs in this process, by work id. */
    private val running = ConcurrentHashMap<UUID, Job>()

    // Named after the library updates that were the first to be taken out of a queue
    private val skippedPreferences: SharedPreferences
        get() = application.getSharedPreferences("library_update_queue", Context.MODE_PRIVATE)

    @IgnorableReturnValue
    override fun enqueue(name: String, policy: ExistingWorkPolicy, request: BackgroundWorkRequest): String {
        val now = nowMillis()
        val work = OneTimeWorkRequestBuilder<BackgroundWorkJob>()
            .of(request)
            // WorkInfo tells neither its input nor its place in the queue
            .addTag("$INPUT_TAG_PREFIX${Json.encodeToString(request.input)}")
            .addTag("$QUEUED_AT_TAG_PREFIX$now")
            .apply {
                request.notBefore?.let { setInitialDelay((it - now).coerceAtLeast(0L), TimeUnit.MILLISECONDS) }
            }
            .build()
        val existing = when (policy) {
            ExistingWorkPolicy.Replace -> WorkManagerPolicy.REPLACE
            ExistingWorkPolicy.Keep -> WorkManagerPolicy.KEEP
            ExistingWorkPolicy.Append -> WorkManagerPolicy.APPEND_OR_REPLACE
        }
        workManager.enqueueUniqueWork(name, existing, work)
        return work.id.toString()
    }

    override fun cancel(name: String) {
        workManager.cancelUniqueWork(name)
    }

    override suspend fun cancelAndJoin(name: String) {
        val ids = workManager.getWorkInfosForUniqueWork(name).await().map(WorkInfo::id)
        workManager.cancelUniqueWork(name).result.await()
        ids.mapNotNull(running::get).joinAll()
    }

    override suspend fun remove(id: String) {
        val uuid = UUID.fromString(id)
        val runningHere = running[uuid]
        if (runningHere != null) runningHere.cancel() else updateSkipped { it + id }
    }

    override suspend fun schedulePeriodic(
        name: String,
        interval: Duration,
        request: BackgroundWorkRequest,
        firstRunIn: Duration,
        flex: Duration?,
    ) {
        val existing = workManager.getWorkInfosForUniqueWork(name).await().firstOrNull { !it.state.isFinished }
        val clockWentBack = existing?.isScheduledBeyondItsPeriod(nowMillis()) == true
        // Updating keeps when the schedule was added, which its initial delay counts from
        val initialDelay = existing?.initialDelayMillis?.takeUnless { clockWentBack } ?: firstRunIn.inWholeMilliseconds
        val builder = if (flex == null) {
            PeriodicWorkRequestBuilder<BackgroundWorkJob>(interval.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        } else {
            PeriodicWorkRequestBuilder<BackgroundWorkJob>(
                interval.inWholeMilliseconds,
                TimeUnit.MILLISECONDS,
                flex.inWholeMilliseconds,
                TimeUnit.MILLISECONDS,
            )
        }
        workManager.enqueueUniquePeriodicWork(
            name,
            if (clockWentBack) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.UPDATE,
            builder.of(request).setInitialDelay(initialDelay, TimeUnit.MILLISECONDS).build(),
        )
    }

    override fun nextRunAt(name: String): Flow<Long?> {
        return workManager.getWorkInfosForUniqueWorkFlow(name)
            .map { infos ->
                infos.firstOrNull { !it.state.isFinished }
                    ?.nextScheduleTimeMillis
                    ?.takeIf { it != Long.MAX_VALUE }
            }
            .distinctUntilChanged()
    }

    override fun works(kind: String): Flow<List<QueuedWork>> {
        return combine(workManager.getWorkInfosFlow(queryOf(kind)), skippedFlow()) { infos, skipped ->
            infos.toQueuedWorks(skipped)
        }
            .distinctUntilChanged()
    }

    override suspend fun currentWorks(kind: String): List<QueuedWork> {
        return workManager.getWorkInfos(queryOf(kind)).await().toQueuedWorks(skipped())
    }

    private fun queryOf(kind: String): WorkQuery = WorkQuery.Builder.fromTags(listOf(kind) + retired.classNamesOf(kind))
        .addStates(WorkInfo.State.entries.filterNot(WorkInfo.State::isFinished))
        .build()

    /** One taken out of the queue only waits to end, so it isn't among them. */
    private fun List<WorkInfo>.toQueuedWorks(skipped: Set<String>): List<QueuedWork> {
        return filter { it.periodicityInfo == null && it.id.toString() !in skipped }
            .map { info ->
                val retiredWorker = retired.among(info.tags)
                QueuedWork(
                    id = info.id.toString(),
                    input = info.tagValue(INPUT_TAG_PREFIX)?.let { Json.decodeFromString(it) }
                        ?: retiredWorker?.queuedInput(info.tags).orEmpty(),
                    queuedAt = info.tagValue(QUEUED_AT_TAG_PREFIX)?.toLongOrNull()
                        ?: retiredWorker?.queuedAt(info.tags)
                        ?: Long.MAX_VALUE,
                    isRunning = info.state == WorkInfo.State.RUNNING,
                )
            }
    }

    private fun WorkInfo.tagValue(prefix: String): String? {
        return tags.firstNotNullOfOrNull { tag -> tag.removePrefix(prefix).takeIf { it != tag } }
    }

    internal suspend fun run(job: BackgroundWorkJob): ListenableWorker.Result = supervisorScope {
        val task = async(start = CoroutineStart.LAZY) { runTask(job, this@supervisorScope) }
        // Registered before the skip check, so taking it out either finds it running or marks it skipped first.
        running[job.id] = task
        try {
            val outcome = if (consumeSkip(job.id.toString())) WorkOutcome.Done else task.await()
            if (outcome == WorkOutcome.RetryLater) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.success()
            }
        } catch (_: CancellationException) {
            // Either it was taken out, or WorkManager stops the worker, which then ends here
            currentCoroutineContext().ensureActive()
            ListenableWorker.Result.success()
        } finally {
            running.remove(job.id)
            // A task that never started would keep the scope from completing
            coroutineContext.cancelChildren()
        }
    }

    private suspend fun runTask(job: BackgroundWorkJob, scope: CoroutineScope): WorkOutcome {
        val work = if (job.retired == null) job.inputData.toWork() else job.retired.read(job.inputData, job.tags)
        val task = work?.let { tasks[it.kind] }
        if (task == null) {
            logcat(LogPriority.WARN) { "No background work for ${work?.kind ?: job.tags}" }
            return WorkOutcome.Failed
        }
        return try {
            task().run(WorkManagerRun(job, work.kind, work.input, scope))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Background work ${work.kind} failed" }
            WorkOutcome.Failed
        }
    }

    private inner class WorkManagerRun(
        private val worker: CoroutineWorker,
        private val kind: String,
        override val input: Map<String, String>,
        private val scope: CoroutineScope,
    ) : BackgroundRun {
        override val id: String = worker.id.toString()
        override val attempt: Int = worker.runAttemptCount

        override suspend fun goForeground() {
            val info = foreground.infoOf(kind, this) ?: return
            try {
                worker.setForeground(info)
            } catch (e: IllegalStateException) {
                // Android refuses it to an app in the background under some restrictions
                logcat(LogPriority.ERROR, e) { "Not allowed to run $kind in the foreground" }
                return
            }
            scope.launch {
                delay(FOREGROUND_POST)
                foreground.settle(info)
            }
            // Ending before the service has called startForeground() would have the system crash the app
            delay(FOREGROUND_START)
        }
    }

    private fun skipped(): Set<String> = skippedPreferences.getStringSet(SKIPPED_KEY, emptySet()).orEmpty()

    /** True once for work [remove] took out while it waited, which then ends without running. */
    @Synchronized
    private fun consumeSkip(id: String): Boolean {
        if (id !in skipped()) return false
        updateSkipped { it - id }
        return true
    }

    @Synchronized
    private fun updateSkipped(change: (Set<String>) -> Set<String>) {
        skippedPreferences.edit { putStringSet(SKIPPED_KEY, change(skipped())) }
    }

    private fun skippedFlow(): Flow<Set<String>> = callbackFlow {
        val preferences = skippedPreferences
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SKIPPED_KEY) trySend(skipped())
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        send(skipped())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // Tags and the key are kept with waiting work, so they never change
    private companion object {
        const val INPUT_TAG_PREFIX = "background-work-input:"
        const val QUEUED_AT_TAG_PREFIX = "background-work-queued-at:"
        const val SKIPPED_KEY = "skipped"

        val FOREGROUND_START = 0.5.seconds
        val FOREGROUND_POST = 1.seconds

        fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
    }
}
