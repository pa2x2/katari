package app.katari.core.work

import app.katari.core.common.platform.PlatformFacility
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/**
 * The platform's background work: it runs the [BackgroundTask] of each request's kind, waits for what the request
 * asks for, tries again after a [WorkOutcome.RetryLater], and keeps what hasn't ended across restarts and updates of
 * the app.
 *
 * Work has a name, and work of one name runs one at a time in the order it was added. Names and kinds are kept with
 * the work, so once released they never change.
 */
@PlatformFacility
interface BackgroundWork {
    /** Whether work runs while the app is closed too, rather than going on at its next launch. */
    val runsWhileClosed: Boolean

    /**
     * Whether work can wait for Wi-Fi, an unmetered network, charging or a battery that isn't low. Where it can't, it
     * waits only for a network of any kind.
     */
    val offersDeviceConditions: Boolean

    /**
     * Adds [request] under [name], unless [policy] keeps what is there. Whatever asks for the work afterwards finds it.
     *
     * @return the id of the new work, which no work has when [policy] kept another.
     */
    @IgnorableReturnValue
    fun enqueue(name: String, policy: ExistingWorkPolicy, request: BackgroundWorkRequest): String

    /** Ends all work and the schedule named [name], running or waiting. */
    fun cancel(name: String)

    /** [cancel], then waits until the work's runs have stopped. */
    suspend fun cancelAndJoin(name: String)

    /** Takes the work [id] out, running or waiting, without holding up or ending the work behind it. */
    suspend fun remove(id: String)

    /**
     * Runs [request] every [interval] as the schedule [name], the first time [firstRunIn] from now. A schedule of that
     * name that already exists keeps its rhythm: its last run, or its first run's time while it hasn't run.
     *
     * @param flex how long before an interval's end the platform may already run it, to run it along with other work.
     */
    suspend fun schedulePeriodic(
        name: String,
        interval: Duration,
        request: BackgroundWorkRequest,
        firstRunIn: Duration = Duration.ZERO,
        flex: Duration? = null,
    )

    /** When the schedule [name] runs next, in milliseconds since the epoch; null while there is no such schedule. */
    fun nextRunAt(name: String): Flow<Long?>

    /** The work of [kind] that hasn't ended, whatever its name. Schedules aren't among it. */
    fun works(kind: String): Flow<List<QueuedWork>>

    suspend fun currentWorks(kind: String): List<QueuedWork>
}

/** Whether work of [kind] runs now, rather than waiting. */
suspend fun BackgroundWork.isRunning(kind: String): Boolean = currentWorks(kind).any(QueuedWork::isRunning)

/** What new work does to unfinished work of the same name. */
enum class ExistingWorkPolicy {
    /** Cancels the unfinished work and starts the new one. */
    Replace,

    /** Keeps the unfinished work and drops the new one. */
    Keep,

    /** Runs the new work after the unfinished work, however that ends. */
    Append,
}

/**
 * Work that hasn't ended.
 *
 * @property queuedAt when it was added, in milliseconds since the epoch; [Long.MAX_VALUE] when unknown.
 * @property isRunning running now, rather than waiting for its turn, its conditions or a retry.
 */
data class QueuedWork(
    val id: String,
    val input: Map<String, String>,
    val queuedAt: Long,
    val isRunning: Boolean,
)
