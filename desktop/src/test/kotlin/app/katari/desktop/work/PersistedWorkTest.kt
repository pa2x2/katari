package app.katari.desktop.work

import app.katari.desktop.storage.TemporaryDesktopDirectories
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class PersistedWorkTest {

    @TempDir
    lateinit var directory: Path

    // Schedules are set up again at every launch and settings change. A schedule that hasn't run yet must keep the
    // first-run time it got, or one set for a time of day the app is never open at moves on each launch and never runs.
    @Test
    fun `a schedule that hasn't run keeps its first-run time when set up again, in a later launch too`() {
        val directories = TemporaryDesktopDirectories(directory)
        PersistedWork(directories).putSchedule("recap", KIND, emptyMap(), firstRunAt = 1_000) shouldBe 1_000

        val nextLaunch = PersistedWork(directories)
        nextLaunch.putSchedule("recap", KIND, emptyMap(), firstRunAt = 5_000) shouldBe 1_000
        nextLaunch.removeSchedule("recap")
        nextLaunch.putSchedule("recap", KIND, emptyMap(), firstRunAt = 9_000) shouldBe 9_000
    }

    private companion object {
        const val KIND = "statistics-recap"
    }
}
