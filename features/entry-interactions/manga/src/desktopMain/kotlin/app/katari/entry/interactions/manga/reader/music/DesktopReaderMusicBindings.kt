package app.katari.entry.interactions.manga.reader.music

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** The desktop has no audio focus, so the music always has the sound there. */
@ContributesTo(AppScope::class)
@BindingContainer
object DesktopReaderMusicBindings {
    @Provides
    internal fun focus(): ReaderMusicFocus = UnsharedReaderMusicFocus
}

private object UnsharedReaderMusicFocus : ReaderMusicFocus {
    override fun request(onChange: (ReaderMusicFocusChange) -> Unit): Boolean = true

    override fun release() = Unit
}
