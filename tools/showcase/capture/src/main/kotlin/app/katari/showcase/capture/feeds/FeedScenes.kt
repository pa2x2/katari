@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.feeds

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.cover
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedScenes {
    @Test
    fun feed() {
        openProfile("Personal")
        openTab(HomeTab.Feeds)
        tap(By.text("Add feed"))
        tap(By.text("Project Gutenberg"))
        tap(By.text("Popular"))
        find(cover("Treasure Island"))
        capture("feed")
    }
}
