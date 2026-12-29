package app.katari.showcase.capture.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.argument
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.enterText
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.hideKeyboard
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.textField
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/**
 * Signs the phone in to the sync group's account (the `syncServer`, `syncUsername` and `syncPassword` arguments), which
 * takes in its library for the desktop to join. Its still is the question every device joining an account asks; the
 * Sync page's shots come once the desktop has joined.
 */
@Suppress("RETURN_VALUE_NOT_USED")
@RunWith(AndroidJUnit4::class)
class SignInScenes {
    @Test
    fun signIn() {
        openProfile("Personal")
        openSettings(MR.strings.sync_title)
        tap(byText(MR.strings.sync_action_sign_in_with_address))
        enterText(textField(MR.strings.sync_server_address), argument("syncServer"))
        enterText(textField(MR.strings.username), argument("syncUsername"))
        enterText(textField(MR.strings.password), argument("syncPassword"))
        hideKeyboard()
        tap(byText(MR.strings.action_sign_in))
        // An account the phone never synced with asks whether it syncs there or only keeps backups; syncing is picked.
        find(byText(MR.strings.sync_use_title))
        capture("sync-server-use")
        tap(byText(MR.strings.action_continue))
        find(By.textStartsWith(wording(MR.strings.sync_status_up_to_date)), SIGN_IN_TIMEOUT_MS)
    }

    private companion object {
        // The first sync sends the whole library; a CI runner's emulator is slow at it.
        const val SIGN_IN_TIMEOUT_MS = 3 * 60_000L
    }
}
