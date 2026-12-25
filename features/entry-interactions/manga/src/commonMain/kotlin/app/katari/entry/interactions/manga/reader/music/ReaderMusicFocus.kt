package app.katari.entry.interactions.manga.reader.music

import app.katari.core.common.platform.PlatformFacility

/**
 * The system's say over the chapter music's sound. On Android that is audio focus, which the reader takes once for
 * all of a chapter's tracks, so one fading into the next never pauses the other, and which pauses another app's music
 * when taken. The desktop has nothing like it, and the music always plays there.
 */
@PlatformFacility
internal interface ReaderMusicFocus {
    /**
     * Takes the sound; false when the system refuses it, as during a call. [onChange] hears, on the main thread, what
     * happens to it until [release].
     */
    fun request(onChange: (ReaderMusicFocusChange) -> Unit): Boolean

    fun release()
}

internal enum class ReaderMusicFocusChange {
    /** Another app took the sound for good, or the headphones came out: the music stops until it is turned on again. */
    Lost,

    /** Another sound plays instead for a while, such as a call or the reader's own read-aloud. */
    LostForNow,

    /** Another sound plays over the music for a while, such as a navigation prompt, and the music plays quieter. */
    Quieter,

    Regained,
}
