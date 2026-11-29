package app.katari.entry.interactions.runtime.usage

import app.katari.telemetry.NamedScreen

/**
 * What telemetry calls the readers and the player on every platform, as the [NamedScreen] each one is: an activity of
 * its own on Android, a screen in the window's navigation on the desktop.
 */
object ViewerScreenNames {
    const val MANGA_READER = "MangaReaderScreen"
    const val ANIME_PLAYER = "AnimePlayerScreen"
    const val BOOK_READER = "BookReaderScreen"
}
