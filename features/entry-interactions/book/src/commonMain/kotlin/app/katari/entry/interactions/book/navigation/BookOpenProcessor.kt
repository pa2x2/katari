package app.katari.entry.interactions.book.navigation

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.reader.window.BookReaderDestination
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal class BookOpenProcessor(private val destination: BookReaderDestination) : EntryOpenProcessor {
    override fun open(context: PlatformContext, entry: Entry, chapter: EntryChapter, options: EntryOpenOptions) {
        entry.requireBook()
        destination.open(context, BookReaderWindowRequest(entryId = entry.id, chapterId = chapter.id))
    }
}
