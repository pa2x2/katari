@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.library

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.restart
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import app.katari.showcase.capture.tapAction
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

@RunWith(AndroidJUnit4::class)
class LibraryScenes {
    @Test
    fun profiles() {
        // The picker marks the profile used last, and scenes run in no set order.
        openProfile("Personal")
        restart()
        find(byText(MR.strings.profiles_choose_profile))
        capture("profiles")
    }

    @Test
    fun library() {
        openProfile("Personal")
        capture("library")
    }

    @Test
    fun familyLibrary() {
        openProfile("Family")
        capture("library-family")
    }

    @Test
    fun mergedEntry() {
        openProfile("Personal")
        openEntry("Pepper&Carrot")
        // The merge's editions, and the episodes of the one read last, are listed once the merge has loaded.
        find(By.text(wording(MR.plurals.merge_versions_count, 2)))
        find(By.text("第8話"))
        capture("merged-entry")
    }

    @Test
    fun updates() {
        openProfile("Family")
        openTab(HomeTab.Updates)
        find(By.textContains("Episode 7"))
        capture("updates")
    }

    /** The seed expects Pepper&Carrot's next episode two days after its last. */
    @Test
    fun upcoming() {
        openProfile("Personal")
        openTab(HomeTab.Updates)
        tapAction(MR.strings.action_view_upcoming)
        find(By.text("Pepper&Carrot"))
        capture("upcoming")
    }
}
