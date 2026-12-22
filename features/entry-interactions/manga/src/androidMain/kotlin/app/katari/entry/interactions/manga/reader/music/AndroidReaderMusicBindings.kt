package app.katari.entry.interactions.manga.reader.music

import android.app.Application
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@ContributesTo(AppScope::class)
@BindingContainer
object AndroidReaderMusicBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun focus(application: Application): ReaderMusicFocus = AndroidReaderMusicFocus(application)
}
