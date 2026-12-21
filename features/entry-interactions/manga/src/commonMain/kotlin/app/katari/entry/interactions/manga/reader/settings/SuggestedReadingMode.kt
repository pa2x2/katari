package app.katari.entry.interactions.manga.reader.settings

import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.SourceSuggestions
import eu.kanade.tachiyomi.source.entry.EntryReadingMode

/**
 * The reading mode a series opens in from its source's suggestion, by flag value: the paged mode of the suggested
 * direction, or for a long strip the person's own kind of long strip, with gaps where that is their [profileDefault].
 */
internal fun suggestedReadingMode(suggestions: SourceSuggestions, profileDefault: Int): Int? {
    val mode = when (suggestions.readingMode ?: return null) {
        EntryReadingMode.RIGHT_TO_LEFT -> ReadingMode.RIGHT_TO_LEFT
        EntryReadingMode.LEFT_TO_RIGHT -> ReadingMode.LEFT_TO_RIGHT
        EntryReadingMode.LONG_STRIP -> if (profileDefault == ReadingMode.CONTINUOUS_VERTICAL.flagValue) {
            ReadingMode.CONTINUOUS_VERTICAL
        } else {
            ReadingMode.WEBTOON
        }
    }
    return mode.flagValue
}
