package app.katari.entry.interactions.book.runtime

import app.katari.entry.interactions.book.navigation.BookOpenProcessor
import app.katari.entry.interactions.book.reader.window.DesktopBookReader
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

/** The desktop's book reader: chapters open in the screen the app's [BookReaderDestination] shows. */
@ContributesTo(AppScope::class)
@BindingContainer
object BookDesktopReaderBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.BOOK)
    internal fun open(destination: BookReaderDestination): EntryOpenProcessor = BookOpenProcessor(destination)

    @Provides
    internal fun reader(reader: DesktopBookReader): BookReader = reader
}
