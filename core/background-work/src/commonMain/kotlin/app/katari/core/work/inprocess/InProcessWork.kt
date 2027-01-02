package app.katari.core.work.inprocess

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.QueuedWork
import app.katari.core.work.WorkBackoff
import app.katari.core.work.WorkOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/**
 * Background work for a platform without a scheduler of its own, run in [scope] while the app is open. A platform binds
 * a class of its own that extends it.
 *
 * [PersistedWork] keeps what hasn't ended and when each schedule last ran, so the next launch goes on with both, and a
 * run the app missed while it was closed runs once. Nothing runs before [start].
 */
abstract class InProcessWork(
    private val scope: CoroutineScope,
    private val network: NetworkConnectivity,
    private val persisted: PersistedWork,
    private val tasks: Map<String, () -> BackgroundTask>,
) : BackgroundWork {
    final override val runsWhileClosed = false
    final override val offersDeviceConditions = false

    private val lock = Any()
    private var isStarted = false

    /** Work that hasn't ended, in the order it was added. */
    private val queued = persisted.pending().mapTo(mutableListOf(), ::Entry)
    private val schedules = persisted.schedules()
        .filterValues { it.intervalMillis != null }
        .mapValuesTo(mutableMapOf()) { (name, kept) -> PeriodicWork(name, kept) }
    private val current = MutableStateFlow(queued.map(Entry::snapshot))
    private val nextRuns = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val runningPasses = MutableStateFlow(0)

    /** Whether some work is running now, which quitting would cut short. */
    val isWorking: Boolean
        get() = runningPasses.value > 0

    /** Lets work run, once everything it reads is ready. */
    fun start() {
        synchronized(lock) {
            isStarted = true
            schedules.values.forEach(PeriodicWork::start)
            queued.map { it.work.name }.distinct().forEach(::startNextLocked)
        }
    }

    override fun works(kind: String): Flow<List<QueuedWork>> {
        return current.map { it.ofKind(kind) }.distinctUntilChanged()
    }

    override suspend fun currentWorks(kind: String): List<QueuedWork> = current.value.ofKind(kind)

    private fun List<Snapshot>.ofKind(kind: String) = filter { it.kind == kind }.map(Snapshot::work)

    @IgnorableReturnValue
    override fun enqueue(name: String, policy: ExistingWorkPolicy, request: BackgroundWorkRequest): String {
        val work = KeptWork(
            id = Uuid.random().toString(),
            kind = request.kind,
            input = request.input,
            queuedAt = nowMillis(),
            storedName = name,
            needsNetwork = request.network != null,
            backoff = request.backoff,
            notBefore = request.notBefore,
        )
        synchronized(lock) {
            val existing = named(name)
            if (policy == ExistingWorkPolicy.Keep && existing.isNotEmpty()) return work.id
            if (policy == ExistingWorkPolicy.Replace) existing.forEach(::cancelLocked)
            queued += Entry(work)
            persisted.add(work)
            startNextLocked(name)
            publishLocked()
        }
        return work.id
    }

    override fun cancel(name: String) {
        synchronized(lock) {
            named(name).forEach(::cancelLocked)
            cancelScheduleLocked(name)
            publishLocked()
        }
    }

    override suspend fun cancelAndJoin(name: String) {
        val jobs = synchronized(lock) {
            val jobs = named(name).mapNotNull(Entry::job) + listOfNotNull(schedules[name]?.job)
            cancel(name)
            jobs
        }
        jobs.joinAll()
    }

    override suspend fun remove(id: String) {
        synchronized(lock) {
            queued.firstOrNull { it.work.id == id }?.let(::cancelLocked)
            publishLocked()
        }
    }

    override suspend fun schedulePeriodic(
        name: String,
        interval: Duration,
        request: BackgroundWorkRequest,
        firstRunIn: Duration,
        flex: Duration?,
    ) {
        synchronized(lock) {
            val kept = persisted.putSchedule(
                name,
                KeptSchedule(
                    kind = request.kind,
                    input = request.input,
                    firstRunAt = nowMillis() + firstRunIn.inWholeMilliseconds,
                    intervalMillis = interval.inWholeMilliseconds,
                    needsNetwork = request.network != null,
                    backoff = request.backoff,
                ),
            )
            val schedule = schedules.getOrPut(name) { PeriodicWork(name, kept) }
            schedule.kept.value = kept
            if (isStarted) schedule.start()
        }
    }

    override fun nextRunAt(name: String): Flow<Long?> = nextRuns.map { it[name] }.distinctUntilChanged()

    /** Waiting work goes first, so cancelling the running one doesn't start the next one to cancel. */
    private fun named(name: String): List<Entry> = queued.filter { it.work.name == name }.sortedBy { it.job != null }

    private fun cancelLocked(entry: Entry) {
        entry.isCancelled = true
        val job = entry.job
        if (job == null) endLocked(entry) else job.cancel()
    }

    private fun cancelScheduleLocked(name: String) {
        schedules.remove(name)?.job?.cancel()
        persisted.removeSchedule(name)
        nextRuns.update { it - name }
    }

    private fun startNextLocked(name: String) {
        if (!isStarted || queued.any { it.work.name == name && it.job != null }) return
        val next = queued.firstOrNull { it.work.name == name } ?: return
        val job = scope.launch {
            next.work.notBefore?.let { delay((it - nowMillis()).coerceAtLeast(0L).milliseconds) }
            runPasses(next.work.id, next.work) { running -> setRunning(next, running) }
        }
        next.job = job
        job.invokeOnCompletion { cause ->
            synchronized(lock) {
                // Cancelled by the app's scope ending rather than by a caller, it is still pending for the next launch.
                val pending = cause is CancellationException && !next.isCancelled
                if (pending) queued.remove(next) else endLocked(next)
                startNextLocked(name)
                publishLocked()
            }
        }
    }

    private fun endLocked(entry: Entry) {
        queued.remove(entry)
        persisted.remove(entry.work.id)
    }

    private fun setRunning(entry: Entry, running: Boolean) {
        synchronized(lock) {
            entry.isRunning = running
            publishLocked()
        }
    }

    private fun publishLocked() {
        current.value = queued.map(Entry::snapshot)
    }

    /** Runs passes of [work] until one doesn't ask to be retried. */
    private suspend fun runPasses(id: String, work: RunnableWork, onRunning: (Boolean) -> Unit = {}) {
        var attempt = 0
        while (true) {
            if (work.needsNetwork) network.state().first { it.isOnline }
            onRunning(true)
            runningPasses.update { it + 1 }
            val outcome = try {
                runPass(InProcessRun(id, attempt, work.input), work.kind)
            } finally {
                runningPasses.update { it - 1 }
                onRunning(false)
            }
            if (outcome != WorkOutcome.RetryLater) return
            delay(work.backoff.delayAfter(attempt))
            attempt++
        }
    }

    private suspend fun runPass(run: BackgroundRun, kind: String): WorkOutcome = try {
        val task = tasks[kind]
        if (task == null) {
            logcat(LogPriority.WARN) { "No background work of kind $kind" }
            WorkOutcome.Failed
        } else {
            task().run(run)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Background work $kind failed" }
        WorkOutcome.Failed
    }

    private class Entry(val work: KeptWork) {
        var job: Job? = null
        var isRunning = false

        /** Taken out by a caller, so it is no longer pending even though its run ends by cancellation. */
        var isCancelled = false

        fun snapshot() = Snapshot(work.kind, QueuedWork(work.id, work.input, work.queuedAt, isRunning))
    }

    private data class Snapshot(val kind: String, val work: QueuedWork)

    private class InProcessRun(
        override val id: String,
        override val attempt: Int,
        override val input: Map<String, String>,
    ) : BackgroundRun {
        override suspend fun goForeground() = Unit
    }

    private inner class PeriodicWork(private val name: String, initial: KeptSchedule) {
        val kept = MutableStateFlow(initial)
        var job: Job? = null
            private set

        fun start() {
            if (job != null) return
            job = scope.launch {
                while (true) {
                    val current = kept.value
                    val interval = current.intervalMillis ?: return@launch
                    val now = nowMillis()
                    val lastRun = persisted.lastRunAt(name)
                    val due = when {
                        lastRun == null -> maxOf(now, current.firstRunAt ?: now)
                        // One the clock went back on runs at once, or it would wait for the clock to catch up
                        lastRun > now -> now
                        else -> maxOf(now, lastRun + interval)
                    }
                    nextRuns.update { it + (name to due) }
                    val changed = withTimeoutOrNull((due - now).milliseconds) { kept.first { it != current } }
                    if (changed != null) continue
                    if (current.needsNetwork) network.state().first { it.isOnline }
                    val startedAt = nowMillis()
                    persisted.recordScheduledRun(name, startedAt)
                    nextRuns.update { it + (name to startedAt + interval) }
                    runPasses(name, current)
                }
            }
        }
    }

    private companion object {
        // WorkManager's bounds, so a backoff means the same on every platform
        val MIN_BACKOFF = 10.seconds
        val MAX_BACKOFF = 5.hours

        fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

        /** How long to wait after run [attempt] asked to be retried, counting runs from 0. */
        fun WorkBackoff.delayAfter(attempt: Int): Duration {
            val delay = if (exponential) {
                initialDelay * (1L shl attempt.coerceAtMost(30)).toDouble()
            } else {
                initialDelay * (attempt + 1)
            }
            return delay.coerceIn(MIN_BACKOFF, MAX_BACKOFF)
        }
    }
}
