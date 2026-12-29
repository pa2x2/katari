package app.katari.showcase.desktop.reader

import app.katari.showcase.desktop.DesktopScene
import app.katari.showcase.desktop.SceneContext
import app.katari.showcase.desktop.chooseProfile
import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import app.katari.showcase.desktop.openLibraryEntry
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.stringResource

/**
 * Sherlock Holmes at the seeded position, paged left to right, which on the wide window shows two pages side by side.
 * The seed reads it scrolling, as the phone shows it.
 */
internal class BookScenes : DesktopScene {
    override fun run(scene: SceneContext) {
        chooseProfile("Personal")
        openLibraryEntry("The Adventures of Sherlock Holmes")
        Desktop.click(readShare())
        // The reader shows the read share once the source has sent the book and it is laid out.
        Desktop.find(Selector.textMatches(Regex("""\d+%""")), BOOK_OPEN_TIMEOUT_MS)
        Desktop.clickToShow(0.5f, 0.5f, READING_MODE)
        Desktop.click(READING_MODE)
        // The settings panel opens at the reading mode, which applies as it is picked; the panel stays open until closed.
        Desktop.click(Selector.text(MR.strings.left_to_right_viewer))
        Desktop.click(CLOSE_SETTINGS)
        Desktop.awaitGone(CLOSE_SETTINGS)
        Desktop.clickToHide(0.5f, 0.5f, READING_MODE)
        // Each page's number shows below it once the book is laid out in pages and the menus are gone.
        Desktop.find(Selector.textMatches(Regex("""\d+ / \d+""")))
        scene.capture("desktop-book")
    }

    /** The book's button with the share read so far, whatever the figure, which ends its words. */
    private fun readShare(): Selector {
        val read = stringResource(MR.strings.book_chapter_progress, 0).removePrefix("0")
        return Selector.textMatches(Regex(""".*\d+${Regex.escape(read)}"""))
    }

    private companion object {
        // The reader's menus show it, at the bottom.
        val READING_MODE = Selector.description(MR.strings.pref_category_reading_mode)
        val CLOSE_SETTINGS = Selector.description(MR.strings.action_close)

        const val BOOK_OPEN_TIMEOUT_MS = 3 * 60_000L
    }
}
