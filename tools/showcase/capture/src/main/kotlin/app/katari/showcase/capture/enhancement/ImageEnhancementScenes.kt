@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.enhancement

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.awaitGone
import app.katari.showcase.capture.ShowcaseDevice.boundsOf
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.dragUp
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.tapToShow
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.reader.openComicEpisode
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** Upscaling comic pages with waifu2x, which setup picked for every series and downloaded. */
@RunWith(AndroidJUnit4::class)
class ImageEnhancementScenes {
    @Test
    fun settings() {
        openProfile("Personal")
        openSettings("Image enhancement")
        find(By.text("waifu2x"))
        capture("image-enhancement-settings")
    }

    /**
     * Two witches of Pepper&Carrot's episode 6, which the pipeline put among the device's pictures, split between the
     * picture as it is and upscaled.
     */
    @Test
    fun compare() {
        openProfile("Personal")
        openSettings("Image enhancement")
        scrollTo(By.text("Compare on a picture"))
        tap(By.text("Compare on a picture"))
        tap(By.text("Choose an image"))
        // The system's photo picker, where the picture is the only one. A tap selects it, and Done hands it over.
        tap(By.descStartsWith("Photo taken"))
        tap(By.text("Done"))
        // The first time, the upscaling says how long it took, which differs from run to run. Picked again, it comes
        // from the cache, and says nothing.
        find(By.text(TOOK), ENHANCING_TIMEOUT_MS)
        tap(By.text("Off"))
        tap(By.text("waifu2x"))
        awaitGone(By.text("Enhancing the picture…"))
        awaitGone(By.text(TOOK))
        settle()
        capture("image-enhancement-compare")
    }

    /** The Appearance tab the reader's upscaling button opens, over the first page of Pepper&Carrot's episode 6. */
    @Test
    fun reader() {
        openProfile("Personal")
        openComicEpisode()
        tapToShow(0.5f, 0.5f, By.desc("Upscaling"))
        tap(By.desc("Upscaling"))
        find(By.text("waifu2x"))
        settle()
        // The tab scrolls only until the upscaling's choices show at its foot, with its scaling filter and sharpening
        // below them, so it is scrolled on to bring the upscaling up under the tabs.
        val tabs = boundsOf(By.text("Appearance")).bottom
        dragUp((boundsOf(By.text("Upscaling")).top - tabs).toFloat() / device.displayHeight)
        capture("reader-upscaling")
    }

    private companion object {
        val TOOK: Pattern = Pattern.compile("\\d+\\.\\d s.*")

        // waifu2x runs on the emulator's processor, a few times slower than on a phone's.
        const val ENHANCING_TIMEOUT_MS = 5 * 60_000L
    }
}
