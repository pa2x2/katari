package app.katari.showcase.capture.translation

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.awaitGone
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.fail
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.signalReady
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.tapLast
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Readies on-page translation of the Japanese episode once, before the scenes run: has the text recognition models
 * installed and accepts the Offline Translator disclosure, which backups leave out. The device is offline until this
 * signals that the app waits to download the models, which the pipeline then hands it
 * (tools/showcase/pipeline/device/model-downloads.ts).
 */
@Suppress("RETURN_VALUE_NOT_USED")
@RunWith(AndroidJUnit4::class)
class TranslationSetup {
    @Test
    fun prepare() {
        openProfile("Personal")
        turnOnIncognito()
        openJapaneseEpisode()
        openTranslationBar()

        // The first time, translating the page opens a list of what it still needs, whose fixes repeat their own labels
        // in the dialogs they open.
        find(By.text("Before translating"))
        tap(By.text(DOWNLOAD))
        find(By.text("Download models?"))
        tapLast(By.text(DOWNLOAD))
        awaitGone(By.text("Download models?"))
        tap(By.text(ACCEPT_DISCLOSURE))
        find(By.textStartsWith("Katari sends selected text"))
        tapLast(By.text(ACCEPT_DISCLOSURE))
        find(By.text("Waiting for a non-metered network"))
        signalReady()
        find(By.text("Everything is ready."), timeoutMs = MODEL_INSTALL_TIMEOUT_MS)
        tap(By.text("Translate"))
        find(By.text("Japanese → English"))
        closeTranslationBar()
    }

    /**
     * Reading here must stay out of the showcase history. The app turns incognito off whenever it launches, so it is
     * turned on from More once the app is running.
     */
    private fun turnOnIncognito() {
        openTab(HomeTab.More)
        tap(By.text(INCOGNITO))
        // The switch reports no state, but turned on it shows a banner with the same title above every screen.
        val deadline = SystemClock.uptimeMillis() + INCOGNITO_TIMEOUT_MS
        while (device.findObjects(By.text(INCOGNITO)).size < 2) {
            if (SystemClock.uptimeMillis() > deadline) fail("Incognito mode never turned on")
            SystemClock.sleep(POLL_MS)
        }
    }

    private companion object {
        const val DOWNLOAD = "Download"
        const val ACCEPT_DISCLOSURE = "Allow on-device translation"

        // The pipeline downloads the models meanwhile when its cache lacks them, 616 MB.
        const val MODEL_INSTALL_TIMEOUT_MS = 10 * 60_000L

        const val INCOGNITO = "Incognito mode"
        const val INCOGNITO_TIMEOUT_MS = 30_000L
        const val POLL_MS = 250L
    }
}
