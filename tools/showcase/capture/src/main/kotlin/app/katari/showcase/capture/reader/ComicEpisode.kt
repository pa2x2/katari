package app.katari.showcase.capture.reader

import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.boundsOf
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.dragUp
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.wording
import tachiyomi.i18n.*
import java.util.regex.Pattern

/** Opens the first page of Pepper&Carrot's English episode 6, which the comic shots read on both apps. */
internal fun openComicEpisode() {
    openEntry("Pepper&Carrot")
    // The merge of the English and Japanese editions lists each episode once, as the edition read last has it:
    // Personal's Japanese one, until a scene reads the English one. The other edition's copy unfolds under it from the
    // row's chip, which counts the copies, one for each edition.
    scrollTo(By.text(EPISODE_6_IN_EITHER))
    if (!device.hasObject(By.text(ENGLISH_EPISODE))) {
        // The Resume button floats over the bottom of the list, and Android leaves out of the tree what it covers, so
        // the episode's row is brought up to the middle of the screen first.
        val below = boundsOf(By.text(JAPANESE_EPISODE)).top - device.displayHeight / 2
        if (below > 0) dragUp(below.toFloat() / device.displayHeight)
        // The chip shows once the merge's editions have loaded, after the episodes.
        val row = By.clickable(true).hasChild(By.text(JAPANESE_EPISODE))
        tap(By.desc(wording(MR.plurals.merge_versions_count, 2)).hasAncestor(row))
        scrollTo(By.text(ENGLISH_EPISODE))
    }
    tap(By.text(ENGLISH_EPISODE))
    val _ = find(By.text("1 / 10"))
    // The page loads after the reader shows its counter.
    settle(extraMs = 3_000)
}

private const val ENGLISH_EPISODE = "The Potion Contest"
private const val JAPANESE_EPISODE = "第6話"
private val EPISODE_6_IN_EITHER = Pattern.compile(
    "${Pattern.quote(ENGLISH_EPISODE)}|${Pattern.quote(JAPANESE_EPISODE)}",
)
