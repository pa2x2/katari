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
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import org.junit.Test
import org.junit.runner.RunWith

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
        openSettings("Sync")
        tap(By.text("Sign in with server address"))
        enterText(textField("Server address"), argument("syncServer"))
        enterText(textField("Username"), argument("syncUsername"))
        enterText(textField("Password"), argument("syncPassword"))
        hideKeyboard()
        tap(By.text("Sign in"))
        // An account the phone never synced with asks whether it syncs there or only keeps backups; syncing is picked.
        find(By.text("Use this server for"))
        capture("sync-server-use")
        tap(By.text("Continue"))
        find(By.textStartsWith("Up to date"), SIGN_IN_TIMEOUT_MS)
    }

    private companion object {
        // The first sync sends the whole library; a CI runner's emulator is slow at it.
        const val SIGN_IN_TIMEOUT_MS = 3 * 60_000L
    }
}
