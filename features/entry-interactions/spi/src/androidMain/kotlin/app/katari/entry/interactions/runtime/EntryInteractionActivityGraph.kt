package app.katari.entry.interactions.runtime

import app.katari.entry.interactions.reader.settings.ReaderBasePreferences
import app.katari.entry.interactions.source.EntryWebViewDestination
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import eu.kanade.tachiyomi.core.security.SecurityPreferences

/** Graph entry points of the readers and players entry interactions open, which Android constructs. */
@ContributesTo(AppScope::class)
interface EntryInteractionActivityGraph {
    val entryInteractionActivityTheme: EntryInteractionActivityTheme
    val entryInteractionCompositionRoot: EntryInteractionCompositionRoot
    val readerBasePreferences: ReaderBasePreferences
    val securityPreferences: SecurityPreferences
    val entryWebViewDestination: EntryWebViewDestination
}
