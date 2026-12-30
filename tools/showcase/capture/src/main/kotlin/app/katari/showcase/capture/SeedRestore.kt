@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.appId
import app.katari.showcase.capture.ShowcaseDevice.argument
import app.katari.showcase.capture.ShowcaseDevice.clearNotifications
import app.katari.showcase.capture.ShowcaseDevice.fail
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.launch
import app.katari.showcase.capture.ShowcaseDevice.shell
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.tapUntil
import app.katari.showcase.capture.homeTab
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/**
 * Brings a fresh install to the seeded state through the app's own screens, since extension trust and the storage
 * location are app state that backups leave out. Expects the seed backup at the content uri in the `seedUri` argument,
 * readable by the app.
 */
@RunWith(AndroidJUnit4::class)
class SeedRestore {
    @Test
    fun restoreSeed() {
        launch()
        tapUntil(homeTab(HomeTab.Browse), Until.hasObject(byText(MR.strings.label_extensions)))
        tapUntil(byText(MR.strings.label_extensions), Until.hasObject(byDescription(MR.strings.ext_trust)))
        tapUntil(byDescription(MR.strings.ext_trust), Until.hasObject(byText(MR.strings.ext_trust)))
        tap(byText(MR.strings.ext_trust))
        chooseStorageLocation()

        shell(
            "am start -a android.intent.action.VIEW -t application/octet-stream -d ${argument("seedUri")} " +
                "--grant-read-uri-permission -n $appId/eu.kanade.tachiyomi.ui.main.MainActivity",
        )
        startRestore()
        awaitRestoreCompleted()
        clearNotifications(wording(MR.strings.restore_completed))
    }

    /**
     * Picks a folder for downloads and automatic backups, as a person does in the first-run guide, which the benchmark
     * build leaves out. Without one, the automatic backups wait for a location and say so in a notification once they
     * have waited a day, which the jump from the real time to the showcase moment makes them seem to have.
     */
    private fun chooseStorageLocation() {
        shell("mkdir -p $STORAGE_PATH")
        openSettings(MR.strings.label_data_storage)
        tap(byText(MR.strings.pref_storage_location))
        // The system's folder picker opens on the shared storage's top, where the folder is listed. The app's own
        // screens name Katari too, so the folder is tapped only once the picker shows.
        find(By.textStartsWith("Files on "))
        tap(By.text(STORAGE_FOLDER))
        find(By.text("Files in $STORAGE_FOLDER"))
        tap(By.text("USE THIS FOLDER"))
        tap(By.text("ALLOW"))
        find(By.text(STORAGE_PATH))
    }

    /**
     * The screen reads the backup before its button works, and a tap before then does nothing. Starting the restore
     * closes the screen, which tells a tap that took; the app keeps a restore already running.
     */
    private fun startRestore() {
        find(byText(MR.strings.pref_restore_backup))
        tapUntil(
            byText(MR.strings.action_restore),
            Until.gone(byText(MR.strings.pref_restore_backup)),
            START_TIMEOUT_MS,
        )
    }

    /**
     * The restore makes each profile active while it fills it in, so the first profile's library shows up while the
     * others are still being written. Only the notification it posts at the very end marks it finished.
     */
    private fun awaitRestoreCompleted() {
        val completed = wording(MR.strings.restore_completed)
        val deadline = SystemClock.uptimeMillis() + RESTORE_TIMEOUT_MS
        while (!shell("dumpsys notification --noredact").contains(completed)) {
            if (SystemClock.uptimeMillis() > deadline) fail("The restore never completed")
            SystemClock.sleep(1_000)
        }
    }

    private companion object {
        const val START_TIMEOUT_MS = 60_000L
        const val RESTORE_TIMEOUT_MS = 180_000L
        const val STORAGE_FOLDER = "Katari"
        const val STORAGE_PATH = "/storage/emulated/0/$STORAGE_FOLDER"
    }
}
