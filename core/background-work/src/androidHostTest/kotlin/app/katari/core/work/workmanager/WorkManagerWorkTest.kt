package app.katari.core.work.workmanager

import androidx.work.Configuration
import androidx.work.ForegroundInfo
import androidx.work.testing.WorkManagerTestInitHelper
import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkOutcome
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [31])
class WorkManagerWorkTest {
    private val application = RuntimeEnvironment.getApplication()
    private val executor = Executors.newFixedThreadPool(4)
    private val started = mapOf("first" to CompletableDeferred<Unit>(), "last" to CompletableDeferred())
    private val ran = CopyOnWriteArrayList<String>()
    private val work: WorkManagerWork = WorkManagerWork(
        application = application,
        tasks = mapOf(
            "update" to {
                BackgroundTask { run ->
                    val name = run.input.getValue("name")
                    ran += name
                    started[name]?.complete(Unit)
                    if (name == "first") awaitCancellation()
                    if (name == "failing") error("failed")
                    WorkOutcome.Done
                }
            },
        ),
        foreground = object : WorkForeground {
            override suspend fun infoOf(kind: String, run: BackgroundRun): ForegroundInfo? = null
            override fun settle(info: ForegroundInfo) = Unit
        },
        retired = RetiredWorkers(emptyMap()),
    )

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            application,
            Configuration.Builder()
                .setExecutor(executor)
                .setTaskExecutor(executor)
                .setWorkerFactory(BackgroundWorkerFactory { work })
                .build(),
        )
    }

    @After
    fun tearDown() {
        WorkManagerTestInitHelper.closeWorkDatabase()
        executor.shutdownNow()
    }

    // WorkManager cancels everything queued behind a cancelled work and fails everything behind a failed one, so one
    // profile's stopped library update took the other profiles' updates with it.
    @Test
    fun `work taken out or failing leaves the work queued behind it to run`() = runBlocking {
        val first = append("first")
        withTimeout(TIMEOUT) { started.getValue("first").await() }
        val waiting = append("waiting")
        append("failing")
        append("last")

        work.remove(waiting)
        work.remove(first)

        withTimeout(TIMEOUT) {
            started.getValue("last").await()
            work.works("update").first { it.isEmpty() }
        }
        ran.shouldContainExactly("first", "failing", "last")
    }

    @IgnorableReturnValue
    private fun append(name: String): String = work.enqueue(
        "updates",
        ExistingWorkPolicy.Append,
        BackgroundWorkRequest(kind = "update", input = mapOf("name" to name)),
    )

    private companion object {
        val TIMEOUT = 20.seconds
    }
}
