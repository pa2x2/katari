package app.katari.entry.interactions.runtime

import app.katari.core.platform.clipboard.TextClipboard
import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.core.platform.share.LinkSharing
import app.katari.entry.interactions.reader.eink.EInkPanel
import app.katari.entry.interactions.reader.eink.ReaderEInkPreferences
import app.katari.entry.interactions.reader.settings.ReaderBasePreferences
import app.katari.entry.interactions.source.EntryWebViewDestination
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import eu.kanade.tachiyomi.core.security.SecurityPreferences

/** Graph entry points of the readers and players entry interactions open, which Android constructs. */
@ContributesTo(AppScope::class)
interface EntryInteractionActivityGraph {
    val entryInteractionActivityTheme: EntryInteractionActivityTheme
    val entryInteractionCompositionRoot: EntryInteractionCompositionRoot
    val readerBasePreferences: ReaderBasePreferences
    val readerEInkPreferences: ReaderEInkPreferences
    val eInkPanel: EInkPanel
    val securityPreferences: SecurityPreferences
    val readerSharedSettingsRegistry: ReaderSharedSettingsRegistry
    val linkOpener: LinkOpener
    val linkSharing: LinkSharing
    val textClipboard: TextClipboard
    val screenIdleInhibitor: ScreenIdleInhibitor
    val entryWebViewDestination: EntryWebViewDestination
}
