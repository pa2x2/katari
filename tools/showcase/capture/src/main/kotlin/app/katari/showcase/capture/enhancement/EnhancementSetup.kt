@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.enhancement

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.tapLast
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Picks waifu2x for the Personal profile's pages and Anime4K for its videos, the upscaling the enhancement scenes show,
 * and downloads what they run, before the scenes run. The files come from GitHub over HTTPS, so this runs with the
 * device clock at the real time; the pinned showcase date fails certificate checks.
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
    }

    private fun pickUpscaling(name: String) {
        tap(By.text("Upscaling"))
        tap(By.text(name))
        find(By.text("Download models?"))
        tapLast(By.text("Download"))
        // The row reads the upscaling's name alone once its files are downloaded and ready, and adds how far they are
        // until then.
        find(By.text(name), MODEL_DOWNLOAD_TIMEOUT_MS)
        settle()
    }

    private companion object {
        const val MODEL_DOWNLOAD_TIMEOUT_MS = 10 * 60_000L
    }
}
