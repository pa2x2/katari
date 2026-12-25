@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.enhancement

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.signalReady
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.tapLast
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Picks waifu2x for the Personal profile's pages and Anime4K for its videos, the upscaling the enhancement scenes show,
 * and has what they run installed, before the scenes run. The device is offline until this signals that the app waits
 * to download the files, which the pipeline then hands it (tools/showcase/pipeline/device/model-downloads.ts).
 */
@RunWith(AndroidJUnit4::class)
class EnhancementSetup {
    @Test
    fun prepare() {
        openProfile("Personal")
        openSettings("Image enhancement")
        pickUpscaling("waifu2x")
        device.pressBack()
        scrollTo(By.text("Video enhancement"))
        tap(By.text("Video enhancement"))
        pickUpscaling("Anime4K")
        signalReady()
        awaitInstalled("Anime4K")
        device.pressBack()
        tap(By.text("Image enhancement"))
        awaitInstalled("waifu2x")
    }

    private fun pickUpscaling(name: String) {
        tap(By.text("Upscaling"))
        tap(By.text(name))
        find(By.text("Download models?"))
        tapLast(By.text("Download"))
        find(By.text("$name · Waiting for a non-metered network"))
    }

    /** The row reads the upscaling's name alone once its files are ready, and adds how far they are until then. */
    private fun awaitInstalled(name: String) {
        find(By.text(name), MODEL_INSTALL_TIMEOUT_MS)
        settle()
    }

    private companion object {
        // The pipeline downloads the files meanwhile when its cache lacks them.
        const val MODEL_INSTALL_TIMEOUT_MS = 10 * 60_000L
    }
}
