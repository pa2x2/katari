@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.appId
import app.katari.showcase.capture.ShowcaseDevice.argument
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.dragUp
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.shell
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openProfile
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/**
 * The docs' walkthrough of bringing a Mihon backup over (the `mihonBackup` argument): the file and the app it was made
 * by, what comes over, what the app settings leave behind, and restoring into a profile named after Mihon. Nothing is
 * restored.
 */
@RunWith(AndroidJUnit4::class)
class BringOverScenes {
    @Test
    fun bringOver() {
        openProfile("Personal")
        // Opened from outside the app, the backup goes to Restore backup, which sends another app's backup on to the
        // tool with the file chosen, as Choose backup file would have.
        shell(
            "am start -a android.intent.action.VIEW -t application/octet-stream -d ${argument("mihonBackup")} " +
                "--grant-read-uri-permission -n $appId/eu.kanade.tachiyomi.ui.main.MainActivity",
        )
        tap(byText(MR.strings.backup_conversion_bring_over_from, "Mihon"))
        find(byText(MR.strings.backup_conversion_detected))
        capture("bring-over-choose")

        tap(byText(MR.strings.backup_conversion_convert))
        find(byText(MR.strings.backup_conversion_what_comes_over))
        capture("bring-over-report")

        tap(byText(MR.strings.app_settings))
        find(byText(MR.strings.backup_conversion_left_behind))
        // Up to the App settings row, with what it leaves behind below it.
        dragUp(LEFT_BEHIND_DRAG)
        capture("bring-over-left")

        tap(byText(MR.strings.action_restore))
        // The profile in use is the one picked first; the row opens the choice.
        tap(By.text("Personal"))
        tap(byText(MR.strings.restore_into_new_profile))
        find(byText(MR.strings.restore_into_new_profile_named, "Mihon"))
        capture("bring-over-restore")
    }

    private companion object {
        const val LEFT_BEHIND_DRAG = 0.3f
    }
}
