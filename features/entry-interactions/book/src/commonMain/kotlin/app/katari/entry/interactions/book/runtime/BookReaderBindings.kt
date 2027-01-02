package app.katari.entry.interactions.book.runtime

import app.katari.entry.interactions.book.navigation.BookOpenProcessor
import app.katari.entry.interactions.book.reader.window.BookReaderHost
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderDestination
import app.katari.entry.interactions.runtime.EntryTypeKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.source.entry.EntryType

/** The book reader: chapters open where the app's [BookReaderDestination] shows it. */
@ContributesTo(AppScope::class)
@BindingContainer
object BookReaderBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.BOOK)
    internal fun open(destination: BookReaderDestination): EntryOpenProcessor = BookOpenProcessor(destination)

    @Provides
    internal fun reader(reader: BookReaderHost): BookReader = reader
}
