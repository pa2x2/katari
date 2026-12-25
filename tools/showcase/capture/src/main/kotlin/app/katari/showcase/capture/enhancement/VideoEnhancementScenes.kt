@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.enhancement

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.boundsOf
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.dragUp
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import app.katari.showcase.capture.reader.onSintelShot
import org.junit.Test
import org.junit.runner.RunWith

/** Upscaling videos with Anime4K, which setup picked for every series and downloaded, in mpv, which setup installed. */
@RunWith(AndroidJUnit4::class)
class VideoEnhancementScenes {
    @Test
    fun settings() {
        openProfile("Personal")
        openSettings("Video enhancement")
        find(By.text("Strength"))
        capture("video-enhancement-settings")
    }

    /**
     * The player's Picture tab over Sintel, which plays in mpv since its upscaling needs it, scrolled until Anime4K's
     * pick heads the panel, with its mode below and its strength after. The landscape panel is too short to also show
     * the strength's choices and how much the video is scaled up.
     */
    @Test
    fun player() = onSintelShot {
        tap(By.desc("Settings"))
        tap(By.text("Picture"))
        val panel = boundsOf(By.scrollable(true).hasDescendant(By.text("Upscaling")))
        val upscaling = boundsOf(By.text("Upscaling"))
        // On the panel, since a drag over the video beside it changes the volume or the brightness.
        dragUp((upscaling.top - panel.top).toFloat() / device.displayHeight, x = upscaling.centerX())
        find(By.text("Strength"))
        capture("player-upscaling")
    }
}
