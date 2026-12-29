package app.katari.showcase.desktop.reader

import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import app.katari.showcase.desktop.openLibraryEntry
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.pluralStringResource

/** Opens the first page of Pepper&Carrot's English episode 6, which the comic shots read on both apps. */
internal fun openComicEpisode() {
    openLibraryEntry("Pepper&Carrot")
    // The merge of the English and Japanese editions lists each episode once, as the edition read last has it:
    // Personal's Japanese one, until a scene reads the English one. The other edition's copy unfolds under it from the
    // row's chip, which counts the copies, one for each edition.
    Desktop.find(EPISODE_6_IN_EITHER)
    if (!Desktop.has(ENGLISH_EPISODE)) {
        val copies = pluralStringResource(MR.plurals.merge_versions_count, 2, 2)
        val row = Desktop.find(JAPANESE_EPISODE).parent?.bounds ?: error("The Japanese episode 6 has no row")
        Desktop.click(
            Selector("copies chip of the Japanese episode 6") {
                copies in it.contentDescriptions && row.contains(it.bounds)
            },
        )
    }
    Desktop.click(ENGLISH_EPISODE)
    Desktop.find(Selector.text("1 / 10"))
}

private val ENGLISH_EPISODE = Selector.text("The Potion Contest")
private val JAPANESE_EPISODE = Selector.text("第6話")
private val EPISODE_6_IN_EITHER = Selector("episode 6 in either edition") {
    ENGLISH_EPISODE.matches(it) || JAPANESE_EPISODE.matches(it)
}
