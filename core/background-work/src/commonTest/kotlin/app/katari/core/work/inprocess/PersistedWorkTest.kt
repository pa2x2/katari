package app.katari.core.work.inprocess

import io.kotest.matchers.shouldBe
import okio.Path.Companion.toOkioPath
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class PersistedWorkTest {

    @TempDir
    lateinit var directory: Path

    private val file by lazy { directory.resolve("work.json") }

    // Schedules are set up again at every launch and settings change. A schedule that hasn't run yet must keep the
    // first-run time it got, or one set for a time of day the app is never open at moves on each launch and never runs.
    @Test
    fun `a schedule that hasn't run keeps its first-run time when set up again, in a later launch too`() {
        persisted().putSchedule("recap", schedule(firstRunAt = 1_000)).firstRunAt shouldBe 1_000

        val nextLaunch = persisted()
        nextLaunch.putSchedule("recap", schedule(firstRunAt = 5_000)).firstRunAt shouldBe 1_000
        nextLaunch.removeSchedule("recap")
        nextLaunch.putSchedule("recap", schedule(firstRunAt = 9_000)).firstRunAt shouldBe 9_000
    }

    // Written by the desktop app's versions before work kept its name and interval.
    @Test
    fun `work and schedules an earlier version kept are still there after the update`() {
        file.writeText(
            """
            {"pending":[{"id":"1","kind":"LibraryUpdate-queue","input":{"profile":"2"},"queuedAt":70}],
            "schedules":{"BackupCreator":{"kind":"BackupCreator","input":{},"lastRunAt":50}}}
            """.trimIndent(),
        )

        val persisted = persisted()
        persisted.pending().single().run { Triple(name, kind, input) } shouldBe
            Triple("LibraryUpdate-queue", "LibraryUpdate-queue", mapOf("profile" to "2"))
        persisted.putSchedule("BackupCreator", schedule(firstRunAt = 9_000)).lastRunAt shouldBe 50
    }

    private fun persisted() = PersistedWork(file.toOkioPath())

    private fun schedule(firstRunAt: Long) =
        KeptSchedule("kind", emptyMap(), firstRunAt = firstRunAt, intervalMillis = 1_000)
}
