package app.katari.desktop.application.classdata

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

class ClassDataFolderTest {

    @TempDir
    lateinit var directory: Path

    private val build by lazy { directory.resolve("build") }
    private val folder by lazy { ClassDataFolder(build) }

    // The JVM goes on writing the record of a run still going, whose classes after the collection would be lost with
    // it, while the record of every run that ended would otherwise pile up in the cache
    @Test
    fun `records of ended runs are collected once and deleted, a running one is kept`() {
        record(processId = 10, "app/Ended")
        record(processId = 20, "app/Running")

        folder.collectSessions { it == 20L }.classCount shouldBe 2
        sessions().map { it.name } shouldBe listOf("pid20.classlist")

        record(processId = 20, "app/Running", "app/Later")
        folder.collectSessions { false }.classCount shouldBe 3
        sessions() shouldBe emptyList()
    }

    // Counting what runs added against the whole collection instead of what the archive was built from would never
    // build it again, leaving out every screen the first runs didn't open
    @Test
    fun `the archive is built again once runs have added enough classes it lacks`() {
        record(processId = 1, *classes(0 until 10))
        val first = folder.collectSessions { false }
        folder.needsBuild(first) shouldBe true

        folder.building.writeText("archive")
        folder.keepBuilt(first)
        folder.needsBuild(first) shouldBe false

        record(processId = 2, *classes(0 until 310))
        folder.needsBuild(folder.collectSessions { false }) shouldBe true
    }

    // The first archive is built from the record of the run still going, which gets its resolved entries only as the
    // run ends: counting classes alone, the archive would stay without the lambdas of all it holds
    @Test
    fun `the archive is built again once its run has ended and recorded the entries it resolved`() {
        record(processId = 1, *classes(0 until 400))
        val running = folder.collectSessions { true }
        folder.building.writeText("archive")
        folder.keepBuilt(running)

        record(processId = 1, *classes(0 until 400), resolved = true)
        folder.needsBuild(folder.collectSessions { false }) shouldBe true
    }

    // Without them every update starts over from nothing: the first screens opened after it freeze the window again,
    // which only shows as slowness. The build that ran last is still running as its update builds the archive, and what
    // it recorded of classes the new build no longer has, or of its own lambdas, isn't true of the new build
    @Test
    fun `a new build starts with the classes the running previous build recorded`() {
        record(processId = 1, "app/Kept", "app/Gone", resolved = true)
        val _ = folder.collectSessions { false }
        record(processId = 2, "app/Later", extra = "@lambda-proxy app/Later run ()V\n")

        val next = directory.resolve("next").also { it.resolve("sessions").createDirectories() }
        ClassDataFolder(next).takeOverPreviousBuild { it != "app/Gone" }

        next.resolve("collected.classlist").readText() shouldBe "app/Kept id: 0\napp/Later id: 1\n@cp app/Kept 1 2\n"
    }

    // Every run that maps the archive records all it holds again and resolves more: taking those would have each start
    // fail a build and then build the same archive over, and the update after it start without one
    @Test
    fun `a full collection takes the classes of later runs and a new build, but not what they resolved`() {
        record(processId = 1, "app/A", "app/B", resolved = true)
        val reduced = checkNotNull(folder.reduce(folder.collectSessions { false }))
        folder.building.writeText("archive")
        folder.keepBuiltReduced(reduced)

        record(processId = 2, "app/A", "app/B", "app/C", resolved = true)
        val _ = folder.collectSessions { false }
        val full = "app/A id: 0\napp/B id: 1\napp/C id: 2\n@cp app/A 1 2\n"
        folder.collected.readText() shouldBe full

        record(processId = 3, "app/D", resolved = true)
        val next = directory.resolve("next").also { it.resolve("sessions").createDirectories() }
        ClassDataFolder(next).run {
            takeOverPreviousBuild { true }
            collected.readText() shouldBe full.replace("@cp", "app/D id: 3\n@cp")
        }
    }

    // The first archive is mostly built before its run has resolved anything: going back to its entries would leave the
    // app without lambdas until its next version. Entries an archive was built from can't be why a later build fails,
    // and building from them again would only double what each start wastes on a full disk
    @Test
    fun `a failed build goes back to the last archive's resolved entries where those are most of them`() {
        fun archiveOf(vararg classes: String) {
            record(processId = 1, *classes, resolved = true)
            folder.building.writeText("archive")
            folder.keepBuilt(folder.collectSessions { false })
        }
        fun resolvedOnceReduced() = folder.reduce(folder.collectSessions { false })?.resolvedClassCount

        archiveOf("app/A")
        folder.reduce(folder.collectSessions { false }) shouldBe null
        record(processId = 2, "app/B", "app/C", "app/D", resolved = true)
        resolvedOnceReduced() shouldBe 2

        archiveOf("app/A", "app/B", "app/C", "app/D")
        record(processId = 3, "app/E", resolved = true)
        resolvedOnceReduced() shouldBe 4
    }

    private fun record(processId: Long, vararg classes: String, resolved: Boolean = false, extra: String = "") {
        val sessions = build.resolve("sessions").createDirectories()
        val names = classes.withIndex().joinToString("") { (id, name) -> "$name id: $id\n" }
        val entries = if (resolved) classes.joinToString("") { "@cp $it 1 2\n" } else ""
        sessions.resolve("pid$processId.classlist").writeText(names + entries + extra)
    }

    private fun sessions() = build.resolve("sessions").listDirectoryEntries()

    private fun classes(range: IntRange) = range.map { "app/C$it" }.toTypedArray()
}
