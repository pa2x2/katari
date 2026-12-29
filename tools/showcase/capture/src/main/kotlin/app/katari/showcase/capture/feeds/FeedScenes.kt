@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.feeds

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.cover
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

@RunWith(AndroidJUnit4::class)
class FeedScenes {
    @Test
    fun feed() {
        openProfile("Personal")
        openTab(HomeTab.Feeds)
        tap(byText(MR.strings.browse_feed_add))
        tap(By.text("Project Gutenberg"))
        tap(byText(MR.strings.popular))
        find(cover("Treasure Island"))
        capture("feed")
    }
}
