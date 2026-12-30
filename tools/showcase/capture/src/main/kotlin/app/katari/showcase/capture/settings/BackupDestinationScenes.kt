@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.clearNotifications
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/**
 * Where automatic backups go, on the phone signed in to the sync group's server, once it has sent the server a backup.
 * That backup is the one the server's web page then lists.
 */
@RunWith(AndroidJUnit4::class)
class BackupDestinationScenes {
    @Test
    fun destinations() {
        openProfile("Personal")
        openSettings(MR.strings.label_data_storage)
        tap(byText(MR.strings.pref_automatic_backups))
        tap(byText(MR.strings.backup_destination_sync_server))
        tap(byText(MR.strings.action_back_up_now))
        find(By.textStartsWith(wording(MR.strings.backup_last_at, "")), BACKUP_TIMEOUT_MS)
        clearNotifications(wording(MR.strings.backup_created))
        device.pressBack()
        find(byText(MR.strings.backup_save_to))
        capture("backup-destinations")
    }

    private companion object {
        // The backup holds both profiles' libraries, and a CI runner's emulator is slow at it.
        const val BACKUP_TIMEOUT_MS = 2 * 60_000L
    }
}
