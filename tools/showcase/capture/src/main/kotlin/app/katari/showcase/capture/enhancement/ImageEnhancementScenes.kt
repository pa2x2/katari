@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.enhancement

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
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
import app.katari.showcase.capture.byDescription
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.reader.openComicEpisode
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*
import java.util.regex.Pattern

/** Upscaling comic pages with waifu2x, which setup picked for every series and downloaded. */
@RunWith(AndroidJUnit4::class)
class ImageEnhancementScenes {
    @Test
    fun settings() {
        openProfile("Personal")
        openSettings(MR.strings.image_enhancement_title)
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
        openSettings(MR.strings.image_enhancement_title)
        scrollTo(byText(MR.strings.image_enhancement_compare))
        tap(byText(MR.strings.image_enhancement_compare))
        tap(byText(MR.strings.action_choose_image))
        // The system's photo picker, where the picture is the only one. A tap selects it, and Done hands it over.
        tap(By.descStartsWith("Photo taken"))
        tap(By.text("Done"))
        // The first time, the upscaling says how long it took, which differs from run to run. Picked again, it comes
        // from the cache, and says nothing.
        val took = took()
        find(took, ENHANCING_TIMEOUT_MS)
        tap(byText(MR.strings.off))
        tap(By.text("waifu2x"))
        awaitGone(byText(MR.strings.image_enhancement_enhancing_picture))
        awaitGone(took)
        settle()
        capture("image-enhancement-compare")
    }

    /** The Appearance tab the reader's upscaling button opens, over the first page of Pepper&Carrot's episode 6. */
    @Test
    fun reader() {
        openProfile("Personal")
        openComicEpisode()
        tapToShow(0.5f, 0.5f, byDescription(MR.strings.pref_image_upscaling))
        tap(byDescription(MR.strings.pref_image_upscaling))
        find(By.text("waifu2x"))
        settle()
        // The tab scrolls only until the upscaling's choices show at its foot, with its scaling filter and sharpening
        // below them, so it is scrolled on to bring the upscaling up under the tabs.
        val tabs = boundsOf(byText(MR.strings.pref_category_appearance)).bottom
        dragUp((boundsOf(byText(MR.strings.pref_image_upscaling)).top - tabs).toFloat() / device.displayHeight)
        capture("reader-upscaling")
    }

    /** How long the upscaling took, whatever the figure, and what follows it in the same line. */
    private fun took(): BySelector {
        val unit = wording(MR.strings.duration_seconds_tenths, 0.0).removePrefix("0.0")
        return By.text(Pattern.compile("""\d+\.\d${Pattern.quote(unit)}.*"""))
    }

    private companion object {
        // waifu2x runs on the emulator's processor, a few times slower than on a phone's.
        const val ENHANCING_TIMEOUT_MS = 5 * 60_000L
    }
}
