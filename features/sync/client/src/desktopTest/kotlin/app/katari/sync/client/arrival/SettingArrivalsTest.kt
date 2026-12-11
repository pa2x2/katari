package app.katari.sync.client.arrival

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.setting.scope.MenuSettings
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SettingArrivalsTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a setting another device changed is listed, and Keep mine puts this device's value back`(): Unit =
        runBlocking {
            synced { a, b ->
                a.animationSpeed().set(1)
                a.sync() shouldBe SyncOutcome.SYNCED
                b.sync() shouldBe SyncOutcome.SYNCED
                a.sync() shouldBe SyncOutcome.SYNCED
                a.arrived(ANIMATION_SPEED).shouldBeEmpty()

                b.animationSpeed().set(750)
                b.sync() shouldBe SyncOutcome.SYNCED
                a.sync() shouldBe SyncOutcome.SYNCED
                a.animationSpeed().get() shouldBe 750
                val arrived = a.arrived(ANIMATION_SPEED).single()
                arrived.keepMine shouldBe KeepMine.OFFERED

                a.arrivals.keepMine(listOf(arrived), everywhere = false)
                a.animationSpeed().get() shouldBe 1
                a.preferences.choices().settingsOff shouldBe setOf(ANIMATION_SPEED)
                a.arrived(ANIMATION_SPEED).single().keepMine shouldBe KeepMine.KEPT_HERE
                a.sync() shouldBe SyncOutcome.SYNCED
                b.sync() shouldBe SyncOutcome.SYNCED
                b.animationSpeed().get() shouldBe 750
            }
        }

    @Test
    fun `Keep mine on every device sends this device's value back and the setting keeps syncing`(): Unit =
        runBlocking {
            synced { a, b ->
                a.animationSpeed().set(1)
                a.sync() shouldBe SyncOutcome.SYNCED
                b.sync() shouldBe SyncOutcome.SYNCED
                b.animationSpeed().set(750)
                b.sync() shouldBe SyncOutcome.SYNCED
                a.sync() shouldBe SyncOutcome.SYNCED

                a.arrivals.keepMine(a.arrived(ANIMATION_SPEED), everywhere = true)
                a.animationSpeed().get() shouldBe 1
                a.preferences.choices() shouldBe ChoiceSet()
                a.sync() shouldBe SyncOutcome.SYNCED
                // Writing the value back is this device's edit, which must not drop the row that says it was kept
                a.arrived(ANIMATION_SPEED).single().keepMine shouldBe KeepMine.KEPT_EVERYWHERE
                b.sync() shouldBe SyncOutcome.SYNCED
                b.animationSpeed().get() shouldBe 1
            }
        }

    @Test
    fun `Keep mine on every device for a setting no longer synced keeps it here`(): Unit = runBlocking {
        synced { a, b ->
            b.animationSpeed().set(750)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.choiceChanges.syncSetting(ANIMATION_SPEED, on = false)

            a.arrivals.keepMine(a.arrived(ANIMATION_SPEED), everywhere = true)
            a.arrived(ANIMATION_SPEED).single().keepMine shouldBe KeepMine.KEPT_HERE
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.animationSpeed().get() shouldBe 750
        }
    }

    @Test
    fun `a setting changed here after it arrived is no longer offered, and keeping it leaves it`(): Unit = runBlocking {
        synced { a, b ->
            b.animationSpeed().set(750)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            val arrived = a.arrived(ANIMATION_SPEED).single()

            a.animationSpeed().set(300)
            a.sync() shouldBe SyncOutcome.SYNCED
            a.arrived(ANIMATION_SPEED).shouldBeEmpty()
            a.arrivals.keepMine(listOf(arrived), everywhere = false)
            a.animationSpeed().get() shouldBe 300
            a.preferences.choices() shouldBe ChoiceSet()
        }
    }

    @Test
    fun `Keep mine on a menu's setting keeps every change to its menu, whichever sync brought it`(): Unit =
        runBlocking {
            synced { a, b ->
                b.filter(DOWNLOADED).set(1)
                b.sync() shouldBe SyncOutcome.SYNCED
                a.sync() shouldBe SyncOutcome.SYNCED
                b.filter(UNREAD).set(2)
                b.sync() shouldBe SyncOutcome.SYNCED
                a.sync() shouldBe SyncOutcome.SYNCED
                val arrived = a.arrivals.changes().first().filter { it.menu == MenuSettings.LIBRARY_FILTERS }
                arrived.map { it.key }.toSet() shouldBe setOf(DOWNLOADED, UNREAD)
                arrived.map { it.batch }.toSet().size shouldBe 2

                a.arrivals.keepMine(listOf(arrived.first()), everywhere = false)
                a.filter(DOWNLOADED).get() shouldBe 0
                a.filter(UNREAD).get() shouldBe 0
                a.preferences.choices() shouldBe ChoiceSet(menusOff = setOf(MenuSettings.LIBRARY_FILTERS))
                val kept = a.arrived(DOWNLOADED) + a.arrived(UNREAD)
                kept.map { it.keepMine }.toSet() shouldBe setOf(KeepMine.KEPT_HERE)
                // What arrived is still told once this device's values are back
                kept.map { it.change?.after }.toSet() shouldBe setOf(1, 2)
            }
        }

    @Test
    fun `a kept setting that syncs again no longer says it is kept here`(): Unit = runBlocking {
        synced { a, b ->
            b.animationSpeed().set(750)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.arrivals.keepMine(a.arrived(ANIMATION_SPEED), everywhere = false)

            a.choiceChanges.syncSetting(ANIMATION_SPEED, on = true)
            a.arrived(ANIMATION_SPEED).single().keepMine shouldBe KeepMine.SYNCED_AGAIN
            a.choiceChanges.syncSetting(ANIMATION_SPEED, on = false)
            a.arrived(ANIMATION_SPEED).single().keepMine shouldBe KeepMine.KEPT_HERE
        }
    }

    private suspend fun synced(test: suspend (SyncingTestDevice, SyncingTestDevice) -> Unit) {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    a.sync() shouldBe SyncOutcome.SYNCED
                    test(a, b)
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.arrived(key: String) = arrivals.changes().first().filter { it.key == key }

    private fun SyncingTestDevice.animationSpeed() =
        local.preferences.profiles.profileStore(1).getInt(ANIMATION_SPEED, 500)

    private fun SyncingTestDevice.filter(key: String) = local.preferences.profiles.profileStore(1).getInt(key, 0)

    private companion object {
        const val ANIMATION_SPEED = "pref_double_tap_anim_speed"
        const val DOWNLOADED = "pref_filter_library_downloaded_v2"
        const val UNREAD = "pref_filter_library_unread_v2"
    }
}
