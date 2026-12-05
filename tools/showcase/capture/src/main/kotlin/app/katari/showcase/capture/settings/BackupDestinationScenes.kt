@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.clearNotifications
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Where automatic backups go, on the phone signed in to the sync group's server, once it has sent the server a backup.
 * That backup is the one the server's web page then lists.
 */
@RunWith(AndroidJUnit4::class)
class BackupDestinationScenes {
    @Test
    fun destinations() {
        openProfile("Personal")
        openSettings("Data and storage")
        tap(By.text("Automatic backups"))
        tap(By.text("Sync server"))
        tap(By.text("Back up now"))
        find(By.textStartsWith("Last backup:"), BACKUP_TIMEOUT_MS)
        clearNotifications(BACKUP_CREATED)
        device.pressBack()
        find(By.text("Save to"))
        capture("backup-destinations")
    }

    private companion object {
        // The backup holds both profiles' libraries, and a CI runner's emulator is slow at it.
        const val BACKUP_TIMEOUT_MS = 2 * 60_000L
        const val BACKUP_CREATED = "Backup created"
    }
}
