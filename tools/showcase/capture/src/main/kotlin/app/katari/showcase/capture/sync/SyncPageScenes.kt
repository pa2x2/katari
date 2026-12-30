package app.katari.showcase.capture.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/** The Sync page once the desktop has joined: the account, both devices and the way to link another. */
@Suppress("RETURN_VALUE_NOT_USED")
@RunWith(AndroidJUnit4::class)
class SyncPageScenes {
    @Test
    fun syncPage() {
        openProfile("Personal")
        openSettings(MR.strings.sync_title)
        find(By.text("Desktop"))
        // The page syncs as it opens.
        find(By.textStartsWith(wording(MR.strings.sync_status_up_to_date)))
        capture("sync-page")
    }
}
