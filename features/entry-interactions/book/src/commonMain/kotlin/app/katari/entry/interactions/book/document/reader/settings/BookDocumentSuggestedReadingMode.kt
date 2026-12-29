package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.viewer.settings.SourceSuggestions
import eu.kanade.tachiyomi.source.entry.EntryReadingMode

/** The reading mode a title opens in from its source's suggestion. */
internal fun suggestedReadingMode(suggestions: SourceSuggestions): BookDocumentReadingMode? =
    when (suggestions.readingMode) {
        EntryReadingMode.RIGHT_TO_LEFT -> BookDocumentReadingMode.PAGED_RTL
        EntryReadingMode.LEFT_TO_RIGHT -> BookDocumentReadingMode.PAGED_LTR
        EntryReadingMode.LONG_STRIP -> BookDocumentReadingMode.SCROLL
        null -> null
    }
