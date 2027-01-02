package app.katari.entry.interactions.book.reader

import app.katari.entry.interactions.reader.window.BookReader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo

/** Graph entry point of the book reader's activity, which Android constructs. */
@ContributesTo(AppScope::class)
interface BookReaderGraph {
    val bookReader: BookReader
}
