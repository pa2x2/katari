package app.katari.upgrade

import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore
import tachiyomi.core.common.preference.Preference

class PendingMigrationsTest {

    private val store = FakePreferenceStore()
    private val ran = mutableListOf<String>()

    @Test
    fun `an install from before names runs no old migration again, and each new one once`() = runTest {
        store.getInt(Preference.appStateKey("last_version_code"), 0).set(132)
        val released = listOf(migration("always", isAlways = true), migration("old", version = 129))

        start(133, released + migration("first"))
        ran shouldBe listOf("always", "first")

        ran.clear()
        start(133, released + migration("first"))
        ran shouldBe emptyList()

        // Two branches merged between the same two builds, the later one listed first
        start(134, released + migration("second") + migration("first") + migration("third"))
        ran shouldBe listOf("always", "second", "third")
    }

    @Test
    fun `a new install never runs what it was installed with, and a failed migration is not tried again`() = runTest {
        start(133, listOf(migration("always", isAlways = true), migration("old", version = 129), migration("first")))
        ran shouldBe listOf("always")

        ran.clear()
        repeat(2) { start(134, listOf(migration("first"), migration("broken", fails = true), migration("second"))) }
        ran shouldBe listOf("broken", "second")
    }

    private suspend fun start(versionCode: Int, migrations: List<Migration>) {
        PendingMigrations(migrations, versionCode, store).run(mockk())
    }

    private fun migration(
        name: String,
        version: Int? = null,
        isAlways: Boolean = false,
        fails: Boolean = false,
    ) = object : Migration {
        override val name = name
        override val version = version
        override val isAlways = isAlways

        override suspend fun invoke(graph: MigrationGraph) {
            ran += name
            check(!fails)
        }
    }
}
