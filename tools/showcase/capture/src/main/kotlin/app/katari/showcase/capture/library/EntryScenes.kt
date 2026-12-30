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
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.cover
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import app.katari.showcase.capture.reader.readShare
import app.katari.showcase.capture.tapAction
import app.katari.showcase.capture.wording
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

@RunWith(AndroidJUnit4::class)
class EntryScenes {
    @Test
    fun activity() {
        openProfile("Personal")
        openEntry("The Adventures of Sherlock Holmes")
        tap(byText(MR.strings.pref_category_about))
        // The chapters slide out as the tab slides in, and a drag before they are gone stops them and brings them back.
        awaitGone(readShare())
        scrollTo(byText(MR.strings.statistics_time_spent))
        tap(byText(MR.strings.statistics_time_spent))
        find(byText(MR.strings.entry_activity_title))
        capture("entry-activity")
    }

    /** Caminandes, from its source, with its episodes' stills and summaries. */
    @Test
    fun episodes() {
        openProfile("Personal")
        openTab(HomeTab.Browse)
        tap(byText(MR.strings.label_sources))
        tap(By.text("Blender Studio"))
        tap(cover("Caminandes"))
        // A series that isn't in the library opens at what it is about.
        tap(byText(MR.strings.episodes))
        find(By.text("Llama Drama"))
        capture("episodes")
    }

    @Test
    fun manageMerge() {
        openProfile("Personal")
        openEntry("Pepper&Carrot")
        // The merge's editions, and the episodes of the one read last, are listed once the merge has loaded.
        find(By.text(wording(MR.plurals.merge_versions_count, 2)))
        find(By.text("第8話"))
        tapAction(MR.strings.action_manage_merge)
        find(byText(MR.strings.action_unmerge))
        capture("manage-merge")
    }
}
