@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.library

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.awaitGone
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.cover
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import app.katari.showcase.capture.tapAction
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntryScenes {
    @Test
    fun activity() {
        openProfile("Personal")
        openEntry("The Adventures of Sherlock Holmes")
        tap(By.text("About"))
        // The chapters slide out as the tab slides in, and a drag before they are gone stops them and brings them back.
        awaitGone(By.textContains("% read"))
        scrollTo(By.text("Time spent"))
        tap(By.text("Time spent"))
        find(By.text("Your activity"))
        capture("entry-activity")
    }

    /** What Pepper&Carrot's source says about it. */
    @Test
    fun about() {
        // Family has the comic on its own, where Personal merges it with its Japanese edition.
        openProfile("Family")
        openEntry("Pepper&Carrot")
        tap(By.text("About"))
        awaitGone(By.textContains("% read"))
        // The seeded library leaves out what only the source knows.
        tapAction("Refresh")
        find(By.text("Original language"))
        capture("entry-about")
    }

    /** Caminandes, from its source, with its episodes' stills and summaries. */
    @Test
    fun episodes() {
        openProfile("Personal")
        openTab(HomeTab.Browse)
        tap(By.text("Sources"))
        tap(By.text("Blender Studio"))
        tap(cover("Caminandes"))
        // A series that isn't in the library opens at what it is about.
        tap(By.text("Episodes"))
        find(By.text("Llama Drama"))
        capture("episodes")
    }

    @Test
    fun manageMerge() {
        openProfile("Personal")
        openEntry("Pepper&Carrot")
        // The merge's editions, and the episodes of the one read last, are listed once the merge has loaded.
        find(By.text("2 versions"))
        find(By.text("第8話"))
        tapAction("Manage merge")
        find(By.text("Unmerge"))
        capture("manage-merge")
    }
}
