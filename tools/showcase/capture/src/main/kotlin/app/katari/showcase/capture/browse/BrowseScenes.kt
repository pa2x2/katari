@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.browse

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.appId
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.dragUp
import app.katari.showcase.capture.ShowcaseDevice.enterText
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.pressKeyboardAction
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.scrollToTop
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.shell
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.cover
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

@RunWith(AndroidJUnit4::class)
class BrowseScenes {
    /** The showcase sources match genres, so one word finds comics in two languages, books, and a film. */
    @Test
    fun globalSearch() {
        openProfile("Personal")
        openTab(HomeTab.Browse)
        // Browse's bar is the field that searches every source. Library fades out under Browse as the tab opens, its
        // own search field with it, so the field is picked by what it searches, and typed in once focused.
        tap(byText(MR.strings.action_search_all_sources))
        enterText(By.clazz("android.widget.EditText").focused(true), "Fantasy")
        pressKeyboardAction()
        tap(byText(MR.strings.all))
        // Sources move to the top as their results arrive, so the list settles once the slowest ones are in.
        find(cover("Sintel"))
        scrollTo(By.descStartsWith("The War of the Worlds"))
        settle()
        // The results' top, then one held drag past the film to the comics in both languages and the books under them;
        // where a swipe stopped differs from run to run.
        scrollToTop()
        dragUp(RESULTS_FRAMING)
        capture("global-search")
    }

    /** The showcase extension supplies every kind of title, which its row shows. */
    @Test
    fun extensions() {
        openProfile("Personal")
        addExtensionStore()
        openTab(HomeTab.Browse)
        tap(byText(MR.strings.label_extensions))
        find(By.text("Showcase"))
        find(By.text(STORE_NAME))
        capture("extensions")
    }

    /** Adds the store the showcase extension counts as coming from, by its link, as people add theirs. */
    private fun addExtensionStore() {
        shell(
            "am start -a android.intent.action.VIEW -d katari://extension-store?url=$STORE_INDEX " +
                "-n $appId/eu.kanade.tachiyomi.ui.main.MainActivity",
        )
        tap(byText(MR.strings.action_add))
        find(By.text(STORE_NAME))
        device.pressBack()
    }

    @Test
    fun migration() {
        openProfile("Personal")
        openTab(HomeTab.Browse)
        tap(byText(MR.strings.label_migration))
        find(By.text("Project Gutenberg"))
        capture("migration")
    }

    private companion object {
        // Of the screen's height: the film's source goes under the filter chips and the next source takes its place.
        const val RESULTS_FRAMING = 0.32f

        // tools/showcase/pipeline/device/extension-store.ts, on the content server.
        const val STORE_INDEX = "http://127.0.0.1:8571/extension-store.json"
        const val STORE_NAME = "Showcase extensions"
    }
}
